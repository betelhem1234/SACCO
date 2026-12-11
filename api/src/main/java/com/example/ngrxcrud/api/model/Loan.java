package com.example.ngrxcrud.api.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "loan")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "loan_request_id")
    private UUID loanRequestId;

    @Column(name = "member_id", nullable = false)
    private UUID memberId;

    @Column(name = "loan_type_id", nullable = false)
    private UUID loanTypeId;

    @Column(name = "requested_amount")
    private BigDecimal requestedAmount;

    @Column(name = "approved_amount", nullable = false)
    private BigDecimal approvedAmount;

    @Column(name = "interest_rate", nullable = false)
    private BigDecimal interestRate;

    @Column(name = "term_months", nullable = false)
    private Integer termMonths;

    @Column(name = "disbursement_date")
    private Long disbursementDate;

    @Column(name = "is_disbursed")
    private Boolean isDisbursed = false;

    @Column(name = "service_fee")
    private BigDecimal serviceFee;

    @Column(name = "insurance_fee")
    private BigDecimal insuranceFee;

    @Column(name = "transfer_fee")
    private BigDecimal transferFee;

    @Column(name = "net_disbursed_amount")
    private BigDecimal netDisbursedAmount;

    @Column(name = "fee_deduction_mode")
    private String feeDeductionMode;

    @Column(name = "amortization_calendar")
    private String amortizationCalendar;

    @Column(name = "service_fee_source")
    private String serviceFeeSource;

    @Column(name = "service_fee_reference_no")
    private String serviceFeeReferenceNo;

    @Column(name = "insurance_fee_source")
    private String insuranceFeeSource;

    @Column(name = "insurance_fee_reference_no")
    private String insuranceFeeReferenceNo;

    @Column(name = "loan_category")
    private String loanCategory = "NORMAL";

    @Column(name = "commission_rate")
    private BigDecimal commissionRate = BigDecimal.ZERO;

    @Column(name = "short_term_amount")
    private BigDecimal shortTermAmount = BigDecimal.ZERO;

    @Column(name = "long_term_amount")
    private BigDecimal longTermAmount = BigDecimal.ZERO;

    // APPROVED, ACTIVE, CLOSED
    @Column(nullable = false, length = 20)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Long createdAt;
}
