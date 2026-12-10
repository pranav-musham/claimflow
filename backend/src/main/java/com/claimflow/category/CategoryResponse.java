package com.claimflow.category;

public record CategoryResponse(Long id, String name) {

    public static CategoryResponse from(ExpenseCategory c) {
        return new CategoryResponse(c.getId(), c.getName());
    }
}
