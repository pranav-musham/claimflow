package com.claimflow.claim.dto;

import com.claimflow.claim.ClaimStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record ClaimSummaryResponse(Long id, String title, ClaimStatus status,
                                   BigDecimal total, Instant createdAt, Instant submittedAt) {

    // SUM over zero rows is NULL, so default it to 0
    public ClaimSummaryResponse {
        total = (total == null) ? BigDecimal.ZERO : total;
    }
}
