package com.claimflow.claim.dto;

import com.claimflow.claim.ClaimStatus;
import com.claimflow.claim.ClaimStatusHistory;

import java.time.Instant;

public record StatusHistoryResponse(ClaimStatus fromStatus, ClaimStatus toStatus,
                                    Long changedById, String changedByName,
                                    String comment, Instant changedAt) {

    public static StatusHistoryResponse from(ClaimStatusHistory h) {
        return new StatusHistoryResponse(h.getFromStatus(), h.getToStatus(),
                h.getChangedBy().getId(), h.getChangedBy().getFullName(),
                h.getComment(), h.getChangedAt());
    }
}