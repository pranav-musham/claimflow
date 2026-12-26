package com.claimflow.claim;

public enum ClaimStatus {
    DRAFT, SUBMITTED, APPROVED, REJECTED, PAID;
    public boolean canMoveTo(ClaimStatus next) {
        return switch (this) {
            case DRAFT -> next == SUBMITTED;
            case SUBMITTED -> next == APPROVED || next == REJECTED;
            case APPROVED -> next == PAID;
            case REJECTED -> next == DRAFT;
            case PAID -> false;     // terminal: money has left the building
        };
    }
}