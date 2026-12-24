package com.claimflow.claim;

import com.claimflow.category.ExpenseCategory;
import com.claimflow.category.ExpenseCategoryRepository;
import com.claimflow.security.TokenService;
import com.claimflow.user.Role;
import com.claimflow.user.User;
import com.claimflow.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Full app + real Postgres, HTTP simulated in memory (no real port).
// @Transactional: every test rolls back, so the dev database stays clean.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ClaimControllerTest {

    private static final String AUTH = "Authorization";

    @Autowired MockMvc mvc;
    @Autowired UserRepository userRepository;
    @Autowired ExpenseCategoryRepository categoryRepository;
    @Autowired ClaimRepository claimRepository;
    @Autowired EntityManager em;
    @Autowired TokenService tokenService;

    User alice;
    User bob;
    ExpenseCategory category;

    @BeforeEach
    void setUp() {
        alice = userRepository.save(new User("cf7-alice@test.com", "x", "Alice", Role.EMPLOYEE));
        bob = userRepository.save(new User("cf7-bob@test.com", "x", "Bob", Role.EMPLOYEE));
        category = categoryRepository.findByActiveTrueOrderByNameAsc().get(0);
    }

    // ---------- helpers ----------

    // a real signed token from the real TokenService: tests the whole auth path
    private String bearer(User user) {
        return "Bearer " + tokenService.issue(user).accessToken();
    }

    // create a draft directly through the repository (faster and clearer than a POST)
    private Claim draftFor(User owner, String amount) {
        Claim claim = new Claim(owner, "Client visit");
        claim.addItem(new ClaimLineItem(category, LocalDate.of(2026, 12, 10),
                new BigDecimal(amount), "Train"));
        claimRepository.save(claim);
        em.flush();
        em.clear();   // forget cached entities: the API must read from the database
        return claim;
    }

    // status has no setter (on purpose), so tests change it the way you did in psql
    private void forceStatus(Long claimId, ClaimStatus status) {
        em.createNativeQuery("update claims set status = :s where id = :id")
                .setParameter("s", status.name())
                .setParameter("id", claimId)
                .executeUpdate();
        em.clear();
    }

    private String itemJson(String amount) {
        return """
               {"categoryId": %d, "expenseDate": "2026-12-10", "amount": %s, "description": "Train"}
               """.formatted(category.getId(), amount);
    }

    private String updateJson(String title, String amount, long version) {
        return """
               {"title": "%s", "description": "edited", "version": %d, "items": [%s]}
               """.formatted(title, version, itemJson(amount));
    }

    // ---------- tests ----------

    @Nested
    class Security {

        @Test
        void noTokenReturns401() throws Exception {
            mvc.perform(get("/api/claims"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void garbageTokenReturns401() throws Exception {
            mvc.perform(get("/api/claims").header(AUTH, "Bearer not.a.jwt"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void tamperedTokenReturns401() throws Exception {
            String token = bearer(alice);
            // change the last character of the signature
            String tampered = token.substring(0, token.length() - 1)
                    + (token.endsWith("A") ? "B" : "A");
            mvc.perform(get("/api/claims").header(AUTH, tampered))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void oldUserIdHeaderIsIgnored() throws Exception {
            // the CF-5 shortcut must not work anymore
            mvc.perform(get("/api/claims").header("X-User-Id", alice.getId()))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Nested
    class Create {

        @Test
        void validClaimReturns201WithLocationAndTotal() throws Exception {
            String body = """
                    {"title": "Client visit Chicago", "items": [%s, %s]}
                    """.formatted(itemJson("45.50"), itemJson("18.25"));

            mvc.perform(post("/api/claims").header(AUTH, bearer(alice))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location", startsWith("/api/claims/")))
                    .andExpect(jsonPath("$.status").value("DRAFT"))
                    .andExpect(jsonPath("$.total").value(63.75))
                    .andExpect(jsonPath("$.version").value(0))
                    .andExpect(jsonPath("$.items.length()").value(2));
        }

        @Test
        void invalidBodyReturns400WithFieldErrors() throws Exception {
            String body = """
                    {"title": "", "items": [{"categoryId": %d, "expenseDate": "2030-01-01", "amount": -5}]}
                    """.formatted(category.getId());

            mvc.perform(post("/api/claims").header(AUTH, bearer(alice))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.title").exists())
                    .andExpect(jsonPath("$.errors['items[0].amount']").exists())
                    .andExpect(jsonPath("$.errors['items[0].expenseDate']").exists());
        }

        @Test
        void unknownCategoryReturns400() throws Exception {
            String body = """
                    {"title": "x", "items": [{"categoryId": 999999, "expenseDate": "2026-12-10", "amount": 10}]}
                    """;
            mvc.perform(post("/api/claims").header(AUTH, bearer(alice))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void tokenForDeletedUserReturns404() throws Exception {
            // a valid, signed token whose user no longer exists
            User ghost = userRepository.save(new User("cf11-ghost@test.com", "x", "Ghost", Role.EMPLOYEE));
            String token = bearer(ghost);
            userRepository.delete(ghost);
            em.flush();

            String body = """
                    {"title": "x", "items": [%s]}
                    """.formatted(itemJson("10.00"));
            mvc.perform(post("/api/claims").header(AUTH, token)
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    class Read {

        @Test
        void listShowsOnlyMyClaimsWithTotals() throws Exception {
            draftFor(alice, "40.00");
            draftFor(bob, "99.00");

            mvc.perform(get("/api/claims").param("page", "0").param("size", "10")
                            .header(AUTH, bearer(alice)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(1))
                    .andExpect(jsonPath("$.content[0].total").value(40.00));
        }

        @Test
        void ownerCanReadDetail() throws Exception {
            Claim claim = draftFor(alice, "40.00");
            mvc.perform(get("/api/claims/{id}", claim.getId()).header(AUTH, bearer(alice)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items[0].categoryName").value(category.getName()));
        }

        @Test
        void someoneElsesClaimReturns404Not403() throws Exception {
            Claim claim = draftFor(alice, "40.00");
            mvc.perform(get("/api/claims/{id}", claim.getId()).header(AUTH, bearer(bob)))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    class Update {

        @Test
        void replacesItemsAndBumpsVersion() throws Exception {
            Claim claim = draftFor(alice, "40.00");

            mvc.perform(put("/api/claims/{id}", claim.getId()).header(AUTH, bearer(alice))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateJson("Corrected", "52.00", 0)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.title").value("Corrected"))
                    .andExpect(jsonPath("$.total").value(52.00))
                    .andExpect(jsonPath("$.version").value(1))
                    .andExpect(jsonPath("$.items.length()").value(1))
                    .andExpect(jsonPath("$.items[0].id").isNumber());
        }

        @Test
        void changingOnlyItemsStillBumpsVersion() throws Exception {
            Claim claim = draftFor(alice, "40.00");   // title "Client visit"

            mvc.perform(put("/api/claims/{id}", claim.getId()).header(AUTH, bearer(alice))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateJson("Client visit", "41.00", 0)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.version").value(1));
        }

        @Test
        void staleVersionReturns409() throws Exception {
            Claim claim = draftFor(alice, "40.00");
            String body = updateJson("First edit", "50.00", 0);

            mvc.perform(put("/api/claims/{id}", claim.getId()).header(AUTH, bearer(alice))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isOk());

            // same request again: the client still thinks the version is 0
            mvc.perform(put("/api/claims/{id}", claim.getId()).header(AUTH, bearer(alice))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isConflict());
        }

        @Test
        void someoneElsesClaimReturns404() throws Exception {
            Claim claim = draftFor(alice, "40.00");
            mvc.perform(put("/api/claims/{id}", claim.getId()).header(AUTH, bearer(bob))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateJson("Hack", "1.00", 0)))
                    .andExpect(status().isNotFound());
        }

        @Test
        void submittedClaimReturns409() throws Exception {
            Claim claim = draftFor(alice, "40.00");
            forceStatus(claim.getId(), ClaimStatus.SUBMITTED);

            mvc.perform(put("/api/claims/{id}", claim.getId()).header(AUTH, bearer(alice))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(updateJson("Too late", "1.00", 0)))
                    .andExpect(status().isConflict());
        }

        @Test
        void missingVersionReturns400() throws Exception {
            Claim claim = draftFor(alice, "40.00");
            String body = """
                    {"title": "No version", "items": [%s]}
                    """.formatted(itemJson("10.00"));

            mvc.perform(put("/api/claims/{id}", claim.getId()).header(AUTH, bearer(alice))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.version").exists());
        }
    }

    @Nested
    class Delete {

        @Test
        void ownerDeletesDraftThenItIsGone() throws Exception {
            Claim claim = draftFor(alice, "40.00");

            mvc.perform(delete("/api/claims/{id}", claim.getId()).header(AUTH, bearer(alice)))
                    .andExpect(status().isNoContent());
            mvc.perform(get("/api/claims/{id}", claim.getId()).header(AUTH, bearer(alice)))
                    .andExpect(status().isNotFound());
        }

        @Test
        void someoneElsesClaimReturns404() throws Exception {
            Claim claim = draftFor(alice, "40.00");
            mvc.perform(delete("/api/claims/{id}", claim.getId()).header(AUTH, bearer(bob)))
                    .andExpect(status().isNotFound());
        }

        @Test
        void submittedClaimReturns409() throws Exception {
            Claim claim = draftFor(alice, "40.00");
            forceStatus(claim.getId(), ClaimStatus.SUBMITTED);

            mvc.perform(delete("/api/claims/{id}", claim.getId()).header(AUTH, bearer(alice)))
                    .andExpect(status().isConflict());
        }
    }
}