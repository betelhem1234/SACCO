package com.example.ngrxcrud.api.model;

public enum LoanPenaltyMethod {
    NONE,
    COMPOUND_INTEREST_OF_INTEREST,
    DAILY_PRORATED,
    TIERED_BY_OVERDUE_MONTHS,
    TIERED_BY_DAYS_BRACKET;

    public static LoanPenaltyMethod fromString(String value) {
        if (value == null || value.isBlank()) {
            return NONE;
        }
        try {
            return LoanPenaltyMethod.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return NONE;
        }
    }
}
