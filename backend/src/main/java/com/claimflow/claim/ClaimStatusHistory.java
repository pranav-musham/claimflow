package com.claimflow.claim;

import com.claimflow.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

// audit rows are write-once: no setters at all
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

    @Enumerated(EnumType.STRING)
    private ClaimStatus fromStatus;

    @Enumerated(EnumType.STRING)
    private ClaimStatus toStatus;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "changed_by")
    private User changedBy;

    private String comment;

    @CreationTimestamp
    @Column(updatable = false)
    private Instant changedAt;

    public ClaimStatusHistory(Claim claim, ClaimStatus fromStatus, ClaimStatus toStatus,
                              User changedBy, String comment) {
        this.claim = claim;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.changedBy = changedBy;
        this.comment = comment;
    }
}