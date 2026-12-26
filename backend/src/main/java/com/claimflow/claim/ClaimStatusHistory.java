package com.claimflow.claim;

import com.claimflow.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

// One row per status change. Append-only: no setters at all, rows are never updated or deleted.
@Entity
@Table(name = "claim_status_history")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ClaimStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "claim_id")
    private Claim claim;

    // null only for a claim's very first recorded change, if one ever starts outside DRAFT
    @Enumerated(EnumType.STRING)
    private ClaimStatus fromStatus;

    @Enumerated(EnumType.STRING)
    private ClaimStatus toStatus;

    // who made the change (employee for submit/reopen, manager for approve/reject, admin for pay)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "changed_by")
    private User changedBy;

    // required for rejections (CF-13), optional otherwise
    private String comment;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant changedAt;

    // package-private: only Claim.changeStatus(...) should create audit rows,
    // so every history row is guaranteed to match a real, validated transition
    ClaimStatusHistory(Claim claim, ClaimStatus fromStatus, ClaimStatus toStatus,
                       User changedBy, String comment) {
        this.claim = claim;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.changedBy = changedBy;
        this.comment = comment;
    }
}