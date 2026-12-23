package com.claimflow.claim.dto;


import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateClaimRequest (@NotBlank @Size(max=150) String title, @Size(max=2000) String description, @NotEmpty @Size(max=50) List< @Valid LineItemRequest> items, @NotNull @PositiveOrZero Long version) {
}
