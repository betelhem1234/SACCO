package com.example.ngrxcrud.api.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "loan_request")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class LoanRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "member_id", nullable = false)
    private UUID memberId;

    @Column(name = "loan_type_id", nullable = false)
    private UUID loanTypeId;

    @Column(name = "requested_amount", nullable = false)
    private BigDecimal requestedAmount;

    @Column(name = "requested_months", nullable = false)
    private Integer requestedMonths;

    private String purpose;

    // PENDING, DOC_VERIFIED, AUDITED, APPROVED, REJECTED
    @Column(nullable = false, length = 30)
    private String status;

    @Column(name = "requested_by")
    private UUID requestedBy;

    @Column(name = "doc_verified_by")
    private UUID docVerifiedBy;

    @Column(name = "doc_verified_at")
    private Long docVerifiedAt;

    @Column(name = "doc_verification_note")
    private String docVerificationNote;

    @Column(name = "audited_by")
    private UUID auditedBy;

    @Column(name = "audited_at")
    private Long auditedAt;

    @Column(name = "audit_note")
    private String auditNote;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "approved_at")
    private Long approvedAt;

    @Column(name = "approved_amount")
    private BigDecimal approvedAmount;

    @Column(name = "rejected_by")
    private UUID rejectedBy;

    @Column(name = "rejected_at")
    private Long rejectedAt;

    @Column(name = "created_at", nullable = false)
    private Long createdAt;

    @Column(name = "warranties", columnDefinition = "TEXT")
    private String warranties;

    @Column(name = "warranty_type", length = 50)
    private String warrantyType;

    @Column(name = "warranty_amount")
    private BigDecimal warrantyAmount;

    @Column(name = "warranty_description")
    private String warrantyDescription;

    @Column(name = "warranty_details", columnDefinition = "TEXT")
    private String warrantyDetails;

    @Column(name = "guarantor_member_id")
    private UUID guarantorMemberId;

    @Column(name = "guarantor_name")
    private String guarantorName;

    @Column(name = "guarantor_phone")
    private String guarantorPhone;

    @Column(name = "property_title_no")
    private String propertyTitleNo;

    @Column(name = "property_location")
    private String propertyLocation;

    @Column(name = "vehicle_plate_no")
    private String vehiclePlateNo;

    @Column(name = "employer_name")
    private String employerName;

    @Column(name = "monthly_salary")
    private BigDecimal monthlySalary;
}
