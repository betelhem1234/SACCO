package com.example.ngrxcrud.api.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.util.UUID;

@Data
public class MemberExitRequestDto {
    private UUID id;
    private UUID memberId;
    private String memberName; // Enriched
    private Long requestDate;
    private String status;
    private boolean savingsPaid;
    private boolean sharesPaid;
    private BigDecimal savingsAmount;
    private BigDecimal sharesAmount;
    private BigDecimal terminationFee;
    private String feeSource;
    private String payoutMethod;
    private String reason;
}
