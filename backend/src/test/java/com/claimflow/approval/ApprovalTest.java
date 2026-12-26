package com.claimflow.approval;

import com.claimflow.category.ExpenseCategory;
import com.claimflow.category.ExpenseCategoryRepository;
import com.claimflow.claim.Claim;
import com.claimflow.claim.ClaimLineItem;
import com.claimflow.claim.ClaimRepository;
import com.claimflow.security.TokenService;
import com.claimflow.user.Role;
import com.claimflow.user.User;
import com.claimflow.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ApprovalTest {

    private static final String AUTH = "Authorization";

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    @Autowired ExpenseCategoryRepository categoryRepository;
    @Autowired ClaimRepository claimRepository;
    @Autowired EntityManager em;
    @Autowired TokenService tokenService;

    User bigBoss;       // Maya's own manager
    User maya;          // manager of Alice
    User otto;          // manager of Bob (another team)
    User alice;
    User bob;
    ExpenseCategory category;

    @BeforeEach
    void setUp() {
        bigBoss = userRepository.save(new User("cf13-boss@test.com", "x", "Big Boss", Role.MANAGER));
        maya = userWithManager("cf13-maya@test.com", "Maya", Role.MANAGER, bigBoss);
        otto = userRepository.save(new User("cf13-otto@test.com", "x", "Otto", Role.MANAGER));
        alice = userWithManager("cf13-alice@test.com", "Alice", Role.EMPLOYEE, maya);
        bob = userWithManager("cf13-bob@test.com", "Bob", Role.EMPLOYEE, otto);
        category = categoryRepository.findByActiveTrueOrderByNameAsc().get(0);
    }

    private User userWithManager(String email, String name, Role role, User manager) {
        User u = new User(email, "x", name, role);
        u.setManager(manager);
        return userRepository.save(u);
    }

    private String bearer(User user) {
        return "Bearer " + tokenService.issue(user).accessToken();
    }

    private Claim draftFor(User owner, String amount) {
        Claim claim = new Claim(owner, "Client visit");
        claim.addItem(new ClaimLineItem(category, LocalDate.of(2026, 12, 10),
                new BigDecimal(amount), "Train"));
        claimRepository.save(claim);
        em.flush();
        em.clear();
        return claim;
    }

    // create a draft and submit it through the real API (the CF-12 endpoint)
    private Claim submittedBy(User owner, String amount) throws Exception {
        Claim claim = draftFor(owner, amount);
        mvc.perform(post("/api/claims/{id}/submit", claim.getId()).header(AUTH, bearer(owner)))
                .andExpect(status().isOk());
        return claim;
    }

    // ---------- role: 403 ----------

    @Test
    void employeeGets403OnQueue() throws Exception {
        mvc.perform(get("/api/approvals").header(AUTH, bearer(alice)))
                .andExpect(status().isForbidden());
    }

    @Test
    void employeeCannotApproveEvenOwnClaim() throws Exception {
        Claim claim = submittedBy(alice, "40.00");
        mvc.perform(post("/api/approvals/{id}/approve", claim.getId()).header(AUTH, bearer(alice)))
                .andExpect(status().isForbidden());
    }

    // ---------- queue ----------

    @Test
    void queueShowsOnlyMyTeamsSubmittedClaims() throws Exception {
        draftFor(alice, "10.00");                 // draft: hidden
        submittedBy(alice, "40.00");              // my team, submitted: shown
        submittedBy(bob, "99.00");                // other team: hidden

        mvc.perform(get("/api/approvals").header(AUTH, bearer(maya)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].employeeName").value("Alice"))
                .andExpect(jsonPath("$.content[0].total").value(40.00))
                .andExpect(jsonPath("$.content[0].submittedAt").isNotEmpty());
    }

    // ---------- approve ----------

    @Test
    void approveMovesToApprovedAndRecordsManager() throws Exception {
        Claim claim = submittedBy(alice, "40.00");

        mvc.perform(post("/api/approvals/{id}/approve", claim.getId()).header(AUTH, bearer(maya)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        mvc.perform(get("/api/claims/{id}/history", claim.getId()).header(AUTH, bearer(alice)))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].toStatus").value("APPROVED"))
                .andExpect(jsonPath("$[1].changedByName").value("Maya"));

        // it left the queue
        mvc.perform(get("/api/approvals").header(AUTH, bearer(maya)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void approvingTwiceReturns409() throws Exception {
        Claim claim = submittedBy(alice, "40.00");
        mvc.perform(post("/api/approvals/{id}/approve", claim.getId()).header(AUTH, bearer(maya)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/approvals/{id}/approve", claim.getId()).header(AUTH, bearer(maya)))
                .andExpect(status().isConflict());
    }

    // ---------- reject ----------

    @Test
    void rejectWithoutCommentReturns400() throws Exception {
        Claim claim = submittedBy(alice, "40.00");
        mvc.perform(post("/api/approvals/{id}/reject", claim.getId()).header(AUTH, bearer(maya))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comment\": \"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.comment").exists());
    }

    @Test
    void fullLoopRejectReopenResubmit() throws Exception {
        Claim claim = submittedBy(alice, "40.00");

        mvc.perform(post("/api/approvals/{id}/reject", claim.getId()).header(AUTH, bearer(maya))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\": \"Missing receipt for the train\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        mvc.perform(post("/api/claims/{id}/reopen", claim.getId()).header(AUTH, bearer(alice)))
                .andExpect(jsonPath("$.status").value("DRAFT"));
        mvc.perform(post("/api/claims/{id}/submit", claim.getId()).header(AUTH, bearer(alice)))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        // DRAFT->SUBMITTED, SUBMITTED->REJECTED (with the comment), REJECTED->DRAFT, DRAFT->SUBMITTED
        mvc.perform(get("/api/claims/{id}/history", claim.getId()).header(AUTH, bearer(alice)))
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[1].toStatus").value("REJECTED"))
                .andExpect(jsonPath("$[1].comment").value("Missing receipt for the train"));
    }

    // ---------- visibility: 404 ----------

    @Test
    void otherTeamsClaimReturns404() throws Exception {
        Claim claim = submittedBy(bob, "99.00");
        mvc.perform(post("/api/approvals/{id}/approve", claim.getId()).header(AUTH, bearer(maya)))
                .andExpect(status().isNotFound());
    }

    @Test
    void teamMembersDraftReturns404() throws Exception {
        Claim claim = draftFor(alice, "10.00");
        mvc.perform(get("/api/approvals/{id}", claim.getId()).header(AUTH, bearer(maya)))
                .andExpect(status().isNotFound());
    }

    @Test
    void managerCannotApproveOwnClaim() throws Exception {
        Claim own = submittedBy(maya, "500.00");   // goes to Big Boss, not to Maya
        mvc.perform(post("/api/approvals/{id}/approve", own.getId()).header(AUTH, bearer(maya)))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/approvals/{id}/approve", own.getId()).header(AUTH, bearer(bigBoss)))
                .andExpect(status().isOk());
    }
}