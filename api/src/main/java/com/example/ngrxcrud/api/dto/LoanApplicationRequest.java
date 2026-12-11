package com.example.ngrxcrud.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class LoanApplicationRequest {
    @NotNull(message = "Member ID is required")
    private UUID memberId;

    @NotNull(message = "Loan type ID is required")
    private UUID loanTypeId;

    @NotNull(message = "Requested amount is required")
    @Positive(message = "Requested loan amount must be positive")
    private BigDecimal requestedAmount;

    @NotNull(message = "Requested months is required")
    @Min(value = 1, message = "Loan term must be at least 1 month")
    private Integer requestedMonths;

    private String purpose;
}
