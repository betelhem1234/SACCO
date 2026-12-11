package com.example.ngrxcrud.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.util.UUID;

@Data
public class SavingRequest {
    @NotNull(message = "Member ID is required")
    private UUID memberId;

    @NotNull(message = "Saving amount is required")
    @Positive(message = "Saving amount must be strictly greater than zero")
    private Double savingAmount;

    @NotNull(message = "Saving date is required")
    private Long savingDate;

    private String ftp;
    private UUID savingType;
    private UUID accountId;
    private String remark;
}
