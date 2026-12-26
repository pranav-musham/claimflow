package com.claimflow.claim;

import com.claimflow.common.exception.ConflictException;
import com.claimflow.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Table(name = "claims")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Claim {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id")
    private User employee;

    @Setter
    private String title;

    @Setter
    private String description;

    // no setter on purpose: status changes will go through business methods in Sprint 4
    @Enumerated(EnumType.STRING)
    private ClaimStatus status = ClaimStatus.DRAFT;

    private Instant submittedAt;

    // optimistic locking: Hibernate bumps this on every update and rejects stale writes
    @Version
    private Long version;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    private Instant updatedAt;

    // mappedBy = the line item's "claim" field owns the foreign key
    // cascade ALL: saving/deleting a claim saves/deletes its items
    // orphanRemoval: removing an item from this list deletes it from the database
    @OneToMany(mappedBy = "claim", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ClaimLineItem> items = new ArrayList<>();

    public Claim(User employee, String title) {
        this.employee = employee;
        this.title = title;
    }

    // helper methods keep BOTH sides of the relationship in sync
    public void addItem(ClaimLineItem item) {
        items.add(item);
        item.setClaim(this);
    }

    public void removeItem(ClaimLineItem item) {
        items.remove(item);
        item.setClaim(null);
    }

    public void replaceItems(List<ClaimLineItem> newItems) {
        new ArrayList<>(items).forEach(this::removeItem);
        newItems.forEach(this::addItem);
    }
    // read-only view so callers can't bypass addItem/removeItem
    public List<ClaimLineItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    // computed, not stored (the normalization decision from CF-3)
    public BigDecimal getTotal() {
        return items.stream()
                .map(ClaimLineItem::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    // The ONLY way to change status (there's no setter, on purpose).
    // Returns the audit row; the caller saves it in the same transaction.
    public ClaimStatusHistory changeStatus(ClaimStatus next, User actor, String comment) {
        if (!status.canMoveTo(next)) {
            throw new ConflictException("Cannot move claim from " + status + " to " + next);
        }
        ClaimStatusHistory entry = new ClaimStatusHistory(this, status, next, actor, comment);
        if (next == ClaimStatus.SUBMITTED) {
            submittedAt = Instant.now();
        }
        status = next;
        return entry;
    }
}