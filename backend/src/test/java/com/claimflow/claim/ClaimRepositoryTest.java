package com.claimflow.claim;

import com.claimflow.category.ExpenseCategory;
import com.claimflow.category.ExpenseCategoryRepository;
import com.claimflow.user.Role;
import com.claimflow.user.User;
import com.claimflow.user.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
// each test runs in a transaction that is ROLLED BACK at the end: no junk left in your DB
@Transactional
class ClaimRepositoryTest {

    @Autowired UserRepository userRepository;
    @Autowired ClaimRepository claimRepository;
    @Autowired ExpenseCategoryRepository categoryRepository;
    @Autowired EntityManager em;

    User employee;
    ExpenseCategory category;

    @BeforeEach
    void setUp() {
        employee = userRepository.save(
                new User("pranav@test.com", "not-a-real-hash", "Pranav", Role.EMPLOYEE));
        // from the V2 seed migration
        category = categoryRepository.findByActiveTrueOrderByNameAsc().get(0);
    }

    @Test
    void savesClaimWithItemsAndComputesTotal() {
        Claim claim = new Claim(employee, "NYC client visit");
        claim.addItem(new ClaimLineItem(category, LocalDate.of(2026, 12, 1),
                new BigDecimal("120.50"), "Train"));
        claim.addItem(new ClaimLineItem(category, LocalDate.of(2026, 12, 1),
                new BigDecimal("45.25"), "Lunch"));
        claimRepository.save(claim);

        // push SQL to the DB, then wipe Hibernate's in-memory cache so the reload really hits Postgres
        em.flush();
        em.clear();

        Claim loaded = claimRepository.findWithItemsById(claim.getId()).orElseThrow();

        assertThat(loaded.getItems()).hasSize(2);
        assertThat(loaded.getStatus()).isEqualTo(ClaimStatus.DRAFT);
        // compare BigDecimal by value, not equals()
        assertThat(loaded.getTotal()).isEqualByComparingTo("165.75");
        assertThat(loaded.getVersion()).isZero();
    }

    @Test
    void nPlusOneDemo() {
        for (int i = 1; i <= 3; i++) {
            Claim c = new Claim(employee, "Claim " + i);
            c.addItem(new ClaimLineItem(category, LocalDate.now(), new BigDecimal("10.00"), "x"));
            claimRepository.save(c);
        }
        em.flush();
        em.clear();

        System.out.println("========== WITHOUT entity graph ==========");
        List<Claim> lazy = claimRepository.findByEmployeeIdOrderByIdAsc(employee.getId());
        lazy.forEach(c -> c.getItems().size());

        em.clear();

        System.out.println("========== WITH entity graph ==========");
        List<Claim> fetched = claimRepository.findAllWithItemsByEmployeeId(employee.getId());
        fetched.forEach(c -> c.getItems().size());

        assertThat(fetched).hasSize(3);
    }
}