package com.claimflow.claim;

import com.claimflow.category.ExpenseCategory;
import com.claimflow.category.ExpenseCategoryRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WorkflowTest {

    private static final String AUTH = "Authorization";

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    @Autowired ExpenseCategoryRepository categoryRepository;
    @Autowired ClaimRepository claimRepository;
    @Autowired EntityManager em;
    @Autowired TokenService tokenService;

    User manager;
    User alice;       // has a manager
    User loner;       // no manager
    ExpenseCategory category;

    @BeforeEach
    void setUp() {
        manager = userRepository.save(new User("cf12-mgr@test.com", "x", "Maya Manager", Role.MANAGER));
        alice = new User("cf12-alice@test.com", "x", "Alice", Role.EMPLOYEE);
        alice.setManager(manager);
        alice = userRepository.save(alice);
        loner = userRepository.save(new User("cf12-loner@test.com", "x", "Loner", Role.EMPLOYEE));
        category = categoryRepository.findByActiveTrueOrderByNameAsc().get(0);
    }

    private String bearer(User user) {
        return "Bearer " + tokenService.issue(user).accessToken();
    }

    private Claim draftFor(User owner) {
        Claim claim = new Claim(owner, "Client visit");
        claim.addItem(new ClaimLineItem(category, LocalDate.of(2026, 12, 10),
                new BigDecimal("40.00"), "Train"));
        claimRepository.save(claim);
        em.flush();
        em.clear();
        return claim;
    }

    // until CF-13 adds the reject endpoint, simulate a manager's rejection in SQL
    private void forceStatus(Long claimId, ClaimStatus status) {
        em.createNativeQuery("update claims set status = :s where id = :id")
                .setParameter("s", status.name()).setParameter("id", claimId).executeUpdate();
        em.clear();
    }

    // ---------- unit-level: the state machine itself ----------

    @Test
    void stateMachineAllowsOnlyLegalMoves() {
        assertThat(ClaimStatus.DRAFT.canMoveTo(ClaimStatus.SUBMITTED)).isTrue();
        assertThat(ClaimStatus.DRAFT.canMoveTo(ClaimStatus.APPROVED)).isFalse();
        assertThat(ClaimStatus.SUBMITTED.canMoveTo(ClaimStatus.REJECTED)).isTrue();
        assertThat(ClaimStatus.REJECTED.canMoveTo(ClaimStatus.DRAFT)).isTrue();
        assertThat(ClaimStatus.PAID.canMoveTo(ClaimStatus.DRAFT)).isFalse();
    }

    @Test
    void entityRejectsIllegalTransition() {
        Claim claim = new Claim(alice, "x");
        assertThatThrownBy(() -> claim.changeStatus(ClaimStatus.PAID, alice, null))
                .hasMessageContaining("Cannot move claim from DRAFT to PAID");
    }

    // ---------- API ----------

    @Test
    void submitMovesDraftToSubmittedAndRecordsHistory() throws Exception {
        Claim claim = draftFor(alice);

        mvc.perform(post("/api/claims/{id}/submit", claim.getId()).header(AUTH, bearer(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.submittedAt").isNotEmpty())
                .andExpect(jsonPath("$.version").value(1));

        mvc.perform(get("/api/claims/{id}/history", claim.getId()).header(AUTH, bearer(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].fromStatus").value("DRAFT"))
                .andExpect(jsonPath("$[0].toStatus").value("SUBMITTED"))
                .andExpect(jsonPath("$[0].changedByName").value("Alice"));
    }

    @Test
    void submitWithoutManagerReturns409() throws Exception {
        Claim claim = draftFor(loner);
        mvc.perform(post("/api/claims/{id}/submit", claim.getId()).header(AUTH, bearer(loner)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("You have no manager assigned to approve this claim"));
    }

    @Test
    void submittingTwiceReturns409() throws Exception {
        Claim claim = draftFor(alice);
        mvc.perform(post("/api/claims/{id}/submit", claim.getId()).header(AUTH, bearer(alice)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/claims/{id}/submit", claim.getId()).header(AUTH, bearer(alice)))
                .andExpect(status().isConflict());
    }

    @Test
    void cannotSubmitSomeoneElsesClaim() throws Exception {
        Claim claim = draftFor(alice);
        mvc.perform(post("/api/claims/{id}/submit", claim.getId()).header(AUTH, bearer(loner)))
                .andExpect(status().isNotFound());
    }

    @Test
    void reopenOnlyWorksOnRejectedClaims() throws Exception {
        Claim claim = draftFor(alice);
        mvc.perform(post("/api/claims/{id}/reopen", claim.getId()).header(AUTH, bearer(alice)))
                .andExpect(status().isConflict());                     // DRAFT -> DRAFT is not a move
    }

    @Test
    void rejectedClaimCanBeReopenedEditedButNotDeleted() throws Exception {
        Claim claim = draftFor(alice);
        mvc.perform(post("/api/claims/{id}/submit", claim.getId()).header(AUTH, bearer(alice)))
                .andExpect(status().isOk());
        forceStatus(claim.getId(), ClaimStatus.REJECTED);

        mvc.perform(post("/api/claims/{id}/reopen", claim.getId()).header(AUTH, bearer(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"));

        // editable again (the version number moved with the status changes, so read it first)
        String detail = mvc.perform(get("/api/claims/{id}", claim.getId()).header(AUTH, bearer(alice)))
                .andReturn().getResponse().getContentAsString();
        int version = com.jayway.jsonpath.JsonPath.read(detail, "$.version");
        String body = """
                {"title": "Fixed", "version": %d,
                 "items": [{"categoryId": %d, "expenseDate": "2026-12-10", "amount": 35.00}]}
                """.formatted(version, category.getId());
        mvc.perform(put("/api/claims/{id}", claim.getId()).header(AUTH, bearer(alice))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());

        // ...but never deletable: its audit history must survive
        mvc.perform(delete("/api/claims/{id}", claim.getId()).header(AUTH, bearer(alice)))
                .andExpect(status().isConflict());
    }

    @Test
    void historyOfSomeoneElsesClaimReturns404() throws Exception {
        Claim claim = draftFor(alice);
        mvc.perform(get("/api/claims/{id}/history", claim.getId()).header(AUTH, bearer(loner)))
                .andExpect(status().isNotFound());
    }
}