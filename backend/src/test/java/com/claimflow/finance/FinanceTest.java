package com.claimflow.finance;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FinanceTest {

    private static final String AUTH = "Authorization";

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    @Autowired ExpenseCategoryRepository categoryRepository;
    @Autowired ClaimRepository claimRepository;
    @Autowired EntityManager em;
    @Autowired TokenService tokenService;

    User admin;
    User maya;     // manager
    User alice;    // reports to Maya
    ExpenseCategory category;

    @BeforeEach
    void setUp() {
        admin = userRepository.save(new User("cf14-admin@test.com", "x", "Fin Admin", Role.ADMIN));
        maya = userRepository.save(new User("cf14-maya@test.com", "x", "Maya", Role.MANAGER));
        User a = new User("cf14-alice@test.com", "x", "Alice", Role.EMPLOYEE);
        a.setManager(maya);
        alice = userRepository.save(a);
        category = categoryRepository.findByActiveTrueOrderByNameAsc().get(0);
    }

    private String bearer(User user) {
        return "Bearer " + tokenService.issue(user).accessToken();
    }

    private Claim draft(String amount) {
        Claim claim = new Claim(alice, "Client visit");
        claim.addItem(new ClaimLineItem(category, LocalDate.of(2026, 12, 10),
                new BigDecimal(amount), "Train"));
        claimRepository.save(claim);
        em.flush();
        em.clear();
        return claim;
    }

    private Claim submitted(String amount) throws Exception {
        Claim claim = draft(amount);
        mvc.perform(post("/api/claims/{id}/submit", claim.getId()).header(AUTH, bearer(alice)))
                .andExpect(status().isOk());
        return claim;
    }

    // the whole real path: employee submits, manager approves
    private Claim approved(String amount) throws Exception {
        Claim claim = submitted(amount);
        mvc.perform(post("/api/approvals/{id}/approve", claim.getId()).header(AUTH, bearer(maya)))
                .andExpect(status().isOk());
        return claim;
    }

    // ---------- role: 403 ----------

    @Test
    void employeeGets403() throws Exception {
        mvc.perform(get("/api/finance/claims").header(AUTH, bearer(alice)))
                .andExpect(status().isForbidden());
    }

    @Test
    void managerGets403() throws Exception {
        Claim claim = approved("40.00");
        mvc.perform(post("/api/finance/claims/{id}/pay", claim.getId()).header(AUTH, bearer(maya)))
                .andExpect(status().isForbidden());
    }

    // ---------- queue ----------

    @Test
    void queueListsApprovedClaimsWithApproverAndTotal() throws Exception {
        approved("40.00");
        submitted("99.00");          // not approved yet: hidden

        mvc.perform(get("/api/finance/claims").header(AUTH, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].employeeName").value("Alice"))
                .andExpect(jsonPath("$.content[0].approvedBy").value("Maya"))
                .andExpect(jsonPath("$.content[0].total").value(40.00))
                .andExpect(jsonPath("$.content[0].approvedAt").isNotEmpty());
    }

    // ---------- pay ----------

    @Test
    void payMovesToPaidAndRecordsAdmin() throws Exception {
        Claim claim = approved("40.00");

        mvc.perform(post("/api/finance/claims/{id}/pay", claim.getId()).header(AUTH, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"));

        // full audit trail: submitted by Alice, approved by Maya, paid by Fin Admin
        mvc.perform(get("/api/claims/{id}/history", claim.getId()).header(AUTH, bearer(alice)))
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].changedByName").value("Alice"))
                .andExpect(jsonPath("$[1].changedByName").value("Maya"))
                .andExpect(jsonPath("$[2].toStatus").value("PAID"))
                .andExpect(jsonPath("$[2].changedByName").value("Fin Admin"));

        // and it left the queue
        mvc.perform(get("/api/finance/claims").header(AUTH, bearer(admin)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void payingUnapprovedClaimReturns409() throws Exception {
        Claim claim = submitted("40.00");
        mvc.perform(post("/api/finance/claims/{id}/pay", claim.getId()).header(AUTH, bearer(admin)))
                .andExpect(status().isConflict());
    }

    @Test
    void payingTwiceReturns409() throws Exception {
        Claim claim = approved("40.00");
        mvc.perform(post("/api/finance/claims/{id}/pay", claim.getId()).header(AUTH, bearer(admin)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/finance/claims/{id}/pay", claim.getId()).header(AUTH, bearer(admin)))
                .andExpect(status().isConflict());
    }

    @Test
    void draftIsInvisibleToFinance() throws Exception {
        Claim claim = draft("40.00");
        mvc.perform(get("/api/finance/claims/{id}", claim.getId()).header(AUTH, bearer(admin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void paidClaimIsFrozenForTheOwner() throws Exception {
        Claim claim = approved("40.00");
        mvc.perform(post("/api/finance/claims/{id}/pay", claim.getId()).header(AUTH, bearer(admin)))
                .andExpect(status().isOk());

        mvc.perform(post("/api/claims/{id}/reopen", claim.getId()).header(AUTH, bearer(alice)))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/claims/{id}", claim.getId()).header(AUTH, bearer(alice)))
                .andExpect(status().isConflict());
    }
}