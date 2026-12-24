package com.claimflow.claim.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateClaimRequest(
        @NotBlank @Size(max = 150) String title,
        @Size(max = 2000) String description,
        // @Valid on the element type: validate each line item too
        @NotEmpty @Size(max = 50) List<@Valid LineItemRequest> items
) {}