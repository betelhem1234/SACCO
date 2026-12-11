package com.example.ngrxcrud.api.model;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "member_exit_requests")
@Data
public class MemberExitRequest {

    @Column(name = "savings_paid", columnDefinition = "boolean default false")
    private boolean savingsPaid = false;

    @Column(name = "shares_paid", columnDefinition = "boolean default false")
    private boolean sharesPaid = false;

    private Long sharesPayoutDate;
    private java.util.UUID sharesPayoutBy;
    private String sharesPayoutMethod;
    private java.util.UUID sharesPayoutAccountId;
    private java.util.UUID sharesPayoutTransferMemberId;
    private java.util.UUID sharesPayoutTransferSavingTypeId;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID memberId;

    @Column(nullable = false)
    private Long requestDate;

    // "PENDING", "APPROVED", "REJECTED"
    @Column(nullable = false)
    private String status;

    private BigDecimal savingsAmount = BigDecimal.ZERO;
    private BigDecimal sharesAmount = BigDecimal.ZERO;

    private BigDecimal terminationFee = BigDecimal.ZERO;
    
    // "SAVING" or "BANK"
    private String feeSource;

    // "BANK" or "CASH"
    private String payoutMethod;
    private UUID payoutAccountId;
    private UUID payoutTransferMemberId;
    private UUID payoutTransferSavingTypeId;
    private Long payoutDate;
    private UUID payoutBy;
    private UUID deductFromSavingTypeId;
    private UUID feeBankAccountId;
    private String feeTransactionReference;

    private UUID approvedBy;
    private Long approvedAt;
    
    private String reason;
}
