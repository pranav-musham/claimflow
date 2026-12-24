package com.claimflow.claim.dto;

import com.claimflow.claim.ClaimLineItem;

import java.math.BigDecimal;
import java.time.LocalDate;

public record LineItemResponse(Long id, Long categoryId, String categoryName,
                               LocalDate expenseDate, BigDecimal amount, String description) {

    public static LineItemResponse from(ClaimLineItem item) {
        return new LineItemResponse(item.getId(), item.getCategory().getId(),
                item.getCategory().getName(), item.getExpenseDate(),
                item.getAmount(), item.getDescription());
    }
}