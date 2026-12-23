package com.claimflow.claim.dto;

import com.claimflow.claim.Claim;
import com.claimflow.claim.ClaimStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ClaimDetailResponse(Long id, String title, String description,
                                  ClaimStatus status, BigDecimal total, Long version,
                                  Instant createdAt, Instant submittedAt,
                                  List<LineItemResponse> items) {

    public static ClaimDetailResponse from(Claim claim) {
        return new ClaimDetailResponse(claim.getId(), claim.getTitle(), claim.getDescription(),
                claim.getStatus(), claim.getTotal(), claim.getVersion(), claim.getCreatedAt(), claim.getSubmittedAt(),
                claim.getItems().stream().map(LineItemResponse::from).toList());
    }
}