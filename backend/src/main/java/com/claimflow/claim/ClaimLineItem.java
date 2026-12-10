package com.claimflow.claim;

import com.claimflow.category.ExpenseCategory;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "claim_line_items")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ClaimLineItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // package-private setter: only Claim.addItem/removeItem should call it
    @Setter(AccessLevel.PACKAGE)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "claim_id")
    private Claim claim;

    @Setter
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private ExpenseCategory category;

    @Setter
    private LocalDate expenseDate;

    @Setter
    @Column(precision = 12, scale = 2)
    private BigDecimal amount;

    @Setter
    private String description;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    public ClaimLineItem(ExpenseCategory category, LocalDate expenseDate,
                         BigDecimal amount, String description) {
        this.category = category;
        this.expenseDate = expenseDate;
        this.amount = amount;
        this.description = description;
    }
}