package com.example.ngrxcrud.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoanApprovalRequest {
    private BigDecimal approvedAmount;

    // Independent Service Fee Payment
    private String serviceFeeSource; // "FROM_SAVING" or "FROM_BANK"
    private UUID serviceFeeAccountId; // paying bank account or saving account
    private UUID serviceFeeSavingId;  // alias / legacy
    private UUID serviceFeeSavingTypeId; // selected saving type if FROM_SAVING
    private String serviceFeeReferenceNo; // bank slip/reference if FROM_BANK

    // Independent Insurance Fee Payment
    private String insuranceFeeSource; // "FROM_SAVING" or "FROM_BANK"
    private UUID insuranceFeeAccountId; // paying bank account or saving account
    private UUID insuranceFeeSavingId;  // alias / legacy
    private UUID insuranceFeeSavingTypeId; // selected saving type if FROM_SAVING
    private String insuranceFeeReferenceNo; // bank slip/reference if FROM_BANK

    // Optional Transfer Fee Payment
    private String transferFeeSource;
    private UUID transferFeeAccountId;

    // Backward compatibility fields
    private String feeSource;
    private UUID feeAccountId;
}
