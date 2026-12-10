package com.claimflow.claim.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record LineItemRequest(
        @NotNull Long categoryId,
        @NotNull @PastOrPresent LocalDate expenseDate,
        // matches NUMERIC(12,2) in the database
        @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @Size(max = 255) String description
) {}