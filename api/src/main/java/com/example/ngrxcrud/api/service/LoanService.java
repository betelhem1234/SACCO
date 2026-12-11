package com.example.ngrxcrud.api.service;

import com.example.ngrxcrud.api.model.*;
import com.example.ngrxcrud.api.repository.*;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.example.ngrxcrud.api.dto.LoanApprovalRequest;
import com.example.ngrxcrud.api.util.EthiopianCalendarUtil;
import com.example.ngrxcrud.api.util.SecurityUtil;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class LoanService {

    @Autowired
    private LoanRequestRepository loanRequestRepository;
    @Autowired
    private LoanRepository loanRepository;
    @Autowired
    private LoanScheduleRepository loanScheduleRepository;
    @Autowired
    private LoanTransactionRepository loanTransactionRepository;
    @Autowired
    private LoanTypeRepository loanTypeRepository;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private SettingRepository settingRepository;
    @Autowired
    private SavingRepository savingRepository;
    @Autowired
    private SavingTypeRepository savingTypeRepository;
    @Autowired
    private WithdrawalRepository withdrawalRepository;
    @Autowired
    private SharePurchaseRepository sharePurchaseRepository;
    @Autowired
    private JournalEntryService journalEntryService;
    @Autowired
    private JournalEntryRepository journalEntryRepository;
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private LoanPenaltyCalculatorService loanPenaltyCalculatorService;
    @Autowired(required = false)
    private AuditService auditService;
    @Autowired(required = false)
    private ApprovalLimitService approvalLimitService;

    // ─── Settings Helpers ─────────────────────────────────────────────────────

    private String readSetting(String key) {
        return settingRepository.findByKey(key).map(Setting::getValue).orElse(null);
    }

    private boolean readBool(String key, boolean def) {
        String v = readSetting(key);
        return v != null ? Boolean.parseBoolean(v.trim()) : def;
    }

    private double readDouble(String key, double def) {
        String v = readSetting(key);
        if (v == null || v.isBlank()) return def;
        try {
            return Double.parseDouble(v.trim());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public boolean requireDocVerification() {
        return readBool("loan_require_doc_verification", false);
    }

    public boolean requireAuditorReview() {
        return readBool("loan_require_auditor_review", false);
    }

    public BigDecimal computeServiceFee(BigDecimal principal, LoanType loanType) {
        String type = readSetting("loan_service_fee_type");
        double rate = readDouble("loan_service_fee_rate", 0.0);
        if (rate <= 0) return BigDecimal.ZERO;
        if ("FLAT".equalsIgnoreCase(type)) {
            return BigDecimal.valueOf(rate).setScale(2, RoundingMode.HALF_UP);
        }
        return principal.multiply(BigDecimal.valueOf(rate))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    public BigDecimal computeInsuranceFee(BigDecimal principal, LoanType loanType) {
        String type = readSetting("loan_insurance_fee_type");
        double rate = readDouble("loan_insurance_fee_rate", 0.0);
        if (rate <= 0) return BigDecimal.ZERO;
        if ("FLAT".equalsIgnoreCase(type)) {
            return BigDecimal.valueOf(rate).setScale(2, RoundingMode.HALF_UP);
        }
        return principal.multiply(BigDecimal.valueOf(rate))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    public BigDecimal computeTransferFee(BigDecimal principal, LoanType loanType) {
        String type = readSetting("loan_transfer_fee_type");
        double rate = readDouble("loan_transfer_fee_rate", 0.0);
        if (rate <= 0) return BigDecimal.ZERO;
        if ("FLAT".equalsIgnoreCase(type)) {
            return BigDecimal.valueOf(rate).setScale(2, RoundingMode.HALF_UP);
        }
        return principal.multiply(BigDecimal.valueOf(rate))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    public UUID getServiceFeeAccount(LoanType loanType) {
        String srvSetting = readSetting("loan_service_fee_account_id");
        if (srvSetting != null && !srvSetting.isBlank()) {
            try { return UUID.fromString(srvSetting); } catch (Exception ignored) {}
        }
        return loanType != null ? loanType.getServiceFeeCollectiveAccount() : null;
    }

    public UUID getInsuranceFeeAccount(LoanType loanType) {
        String insSetting = readSetting("loan_insurance_fee_account_id");
        if (insSetting != null && !insSetting.isBlank()) {
            try { return UUID.fromString(insSetting); } catch (Exception ignored) {}
        }
        return loanType != null ? loanType.getInsuranceFeeCollectiveAccount() : null;
    }

    public UUID getTransferFeeAccount(LoanType loanType) {
        String trfSetting = readSetting("loan_transfer_fee_account_id");
        if (trfSetting != null && !trfSetting.isBlank()) {
            try { return UUID.fromString(trfSetting); } catch (Exception ignored) {}
        }
        return loanType != null ? loanType.getTransferFeeCollectiveAccount() : null;
    }

    // ─── Loan Request ─────────────────────────────────────────────────────────

    @Transactional
    public LoanRequest createLoanRequest(LoanRequest req) {
        return createLoanRequest(req, null);
    }

    @Transactional
    public LoanRequest createLoanRequest(LoanRequest req, UUID requestedBy) {
        if (req.getMemberId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Borrower member is required");
        }
        if (req.getLoanTypeId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Loan type is required");
        }

        Member member = memberRepository.findById(req.getMemberId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Member not found"));

        LoanType loanType = loanTypeRepository.findById(req.getLoanTypeId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Loan type not found"));

        if (req.getRequestedAmount() == null || req.getRequestedAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Requested amount must be greater than 0");
        }

        // Validate Loan Type Maximum Amount
        if (loanType.getRequiredMaximumAmount() != null && loanType.getRequiredMaximumAmount().compareTo(BigDecimal.ZERO) > 0) {
            if (req.getRequestedAmount().compareTo(loanType.getRequiredMaximumAmount()) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Requested amount (" + req.getRequestedAmount() + " ETB) exceeds the maximum allowed limit of " +
                                loanType.getRequiredMaximumAmount() + " ETB for " + loanType.getName());
            }
        }

        // Validate Loan Term Months
        if (req.getRequestedMonths() == null || req.getRequestedMonths() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Requested repayment months must be greater than 0");
        }
        if (loanType.getMaximumRepaymentMonths() != null && loanType.getMaximumRepaymentMonths().compareTo(BigDecimal.ZERO) > 0) {
            if (BigDecimal.valueOf(req.getRequestedMonths()).compareTo(loanType.getMaximumRepaymentMonths()) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Requested term (" + req.getRequestedMonths() + " months) exceeds the maximum allowed repayment term of " +
                                loanType.getMaximumRepaymentMonths().intValue() + " months for " + loanType.getName());
            }
        }

        // Validate Required Saving Percentage
        if (loanType.getRequiredSavingPercentage() != null && loanType.getRequiredSavingPercentage().compareTo(BigDecimal.ZERO) > 0) {
            double totalSavings = savingRepository.findByMemberId(req.getMemberId()).stream()
                    .filter(s -> SavingStatus.resolve(s.getStatus()).postsToLedger())
                    .mapToDouble(s -> s.getSavingAmount() != null ? s.getSavingAmount() : 0.0)
                    .sum();
            double totalWithdrawals = withdrawalRepository.findByMemberId(req.getMemberId()).stream()
                    .filter(w -> WithdrawalStatus.resolve(w.getStatus()).postsToLedger() || w.getStatus() == WithdrawalStatus.APPROVED)
                    .mapToDouble(w -> w.getAmount() != null ? w.getAmount() : 0.0)
                    .sum();
            double netSavings = Math.max(0.0, totalSavings - totalWithdrawals);

            BigDecimal requiredSavingAmount = req.getRequestedAmount()
                    .multiply(loanType.getRequiredSavingPercentage())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

            if (BigDecimal.valueOf(netSavings).compareTo(requiredSavingAmount) < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Member savings balance (" + netSavings + " ETB) is insufficient. " +
                                loanType.getName() + " requires at least " + loanType.getRequiredSavingPercentage() + "% savings (" +
                                requiredSavingAmount + " ETB) for a loan of " + req.getRequestedAmount() + " ETB.");
            }
        }

        // Validate Required Share Percentage
        if (loanType.getRequiredSharePercentage() != null && loanType.getRequiredSharePercentage().compareTo(BigDecimal.ZERO) > 0) {
            double totalShares = sharePurchaseRepository.findByMemberId(req.getMemberId()).stream()
                    .filter(p -> ShareStatus.resolve(p.getStatus()) == ShareStatus.POSTED)
                    .mapToDouble(p -> p.getTotalAmount() != null ? p.getTotalAmount() : 0.0)
                    .sum();
            BigDecimal requiredShareAmount = req.getRequestedAmount()
                    .multiply(loanType.getRequiredSharePercentage())
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);

            if (BigDecimal.valueOf(totalShares).compareTo(requiredShareAmount) < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Member share capital (" + totalShares + " ETB) is insufficient. " +
                                loanType.getName() + " requires at least " + loanType.getRequiredSharePercentage() + "% shares (" +
                                requiredShareAmount + " ETB) for a loan of " + req.getRequestedAmount() + " ETB.");
            }
        }

        // Validate Warranty Information (single or JSON array)
        boolean hasWarranties = (req.getWarranties() != null && !req.getWarranties().isBlank() && !req.getWarranties().trim().equals("[]"));
        boolean hasSingleWarranty = (req.getWarrantyType() != null && !req.getWarrantyType().isBlank());

        if (!hasWarranties && !hasSingleWarranty) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one warranty / collateral item is required");
        }
        if (req.getWarrantyAmount() != null && req.getWarrantyAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Warranty amount/valuation must be greater than 0");
        }
        if ("GUARANTOR".equalsIgnoreCase(req.getWarrantyType())) {
            if (req.getGuarantorMemberId() != null && req.getGuarantorMemberId().equals(req.getMemberId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Guarantor cannot be the borrower member");
            }
            if ((req.getGuarantorName() == null || req.getGuarantorName().isBlank()) && req.getGuarantorMemberId() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Guarantor name or member selection is required");
            }
        }

        req.setRequestedBy(requestedBy);
        req.setStatus("PENDING");
        req.setCreatedAt(System.currentTimeMillis());
        LoanRequest saved = loanRequestRepository.save(req);

        if (requireDocVerification()) {
            notificationService.notifyApprovers("LOAN_DOC_VERIFY", "LOAN_DOC_VERIFICATION_PENDING",
                    "Loan application awaiting document verification",
                    "A loan request of " + saved.getRequestedAmount() + " ETB awaits document verification.",
                    "LOAN", saved.getId());
        } else if (requireAuditorReview()) {
            notificationService.notifyApprovers("LOAN_AUDIT_REVIEW", "LOAN_AUDIT_PENDING",
                    "Loan application awaiting auditor review",
                    "A loan request of " + saved.getRequestedAmount() + " ETB awaits auditor review.",
                    "LOAN", saved.getId());
        } else {
            notificationService.notifyApprovers("LOAN_APPROVE", "LOAN_PENDING",
                    "Loan request pending approval",
                    "A loan request of " + saved.getRequestedAmount() + " was submitted and needs your approval.",
                    "LOAN", saved.getId());
        }
        return saved;
    }

    public List<LoanRequest> getAllRequests() {
        return loanRequestRepository.findAll();
    }

    public Page<LoanRequest> getRequestsPaged(Pageable pageable) {
        return loanRequestRepository.findAll(pageable);
    }

    public LoanRequest getRequestById(UUID id) {
        return loanRequestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan request not found"));
    }

    // ─── Stage Transitions: Document Verification & Auditor Review ───────────

    @Transactional
    public LoanRequest verifyDocuments(UUID requestId, UUID officerId, String note) {
        LoanRequest request = loanRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan request not found"));

        if (!"PENDING".equals(request.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PENDING requests can be verified");
        }

        request.setStatus("DOC_VERIFIED");
        request.setDocVerifiedBy(officerId);
        request.setDocVerifiedAt(System.currentTimeMillis());
        request.setDocVerificationNote(note);
        LoanRequest saved = loanRequestRepository.save(request);

        notificationService.notifyUser(saved.getRequestedBy(), "LOAN_DOCS_VERIFIED",
                "Loan documents verified",
                "Your loan application documents have been verified.",
                "LOAN", requestId);

        if (requireAuditorReview()) {
            notificationService.notifyApprovers("LOAN_AUDIT_REVIEW", "LOAN_AUDIT_PENDING",
                    "Loan application awaiting auditor review",
                    "Loan request of " + saved.getRequestedAmount() + " ETB documents verified; ready for audit.",
                    "LOAN", saved.getId());
        } else {
            notificationService.notifyApprovers("LOAN_APPROVE", "LOAN_PENDING",
                    "Loan application ready for approval",
                    "Loan request of " + saved.getRequestedAmount() + " ETB verified and ready for approval.",
                    "LOAN", saved.getId());
        }
        return saved;
    }

    @Transactional
    public LoanRequest auditReview(UUID requestId, UUID auditorId, String note) {
        LoanRequest request = loanRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan request not found"));

        if (!"DOC_VERIFIED".equals(request.getStatus()) && !"PENDING".equals(request.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request is not in a valid stage for auditor review");
        }

        request.setStatus("AUDITED");
        request.setAuditedBy(auditorId);
        request.setAuditedAt(System.currentTimeMillis());
        request.setAuditNote(note);
        LoanRequest saved = loanRequestRepository.save(request);

        notificationService.notifyUser(saved.getRequestedBy(), "LOAN_AUDITED",
                "Loan audit completed",
                "Your loan application audit review has been completed.",
                "LOAN", requestId);

        notificationService.notifyApprovers("LOAN_APPROVE", "LOAN_PENDING",
                "Loan application ready for committee approval",
                "Loan request of " + saved.getRequestedAmount() + " ETB audited and ready for approval.",
                "LOAN", saved.getId());

        return saved;
    }

    // ─── Loan Approval ────────────────────────────────────────────────────────

    @Transactional
    public Loan approveLoanRequest(UUID requestId, UUID approvedBy) {
        return approveLoanRequest(requestId, approvedBy, new LoanApprovalRequest());
    }

    @Transactional
    public Loan approveLoanRequest(UUID requestId, UUID approvedBy, String feeSource, UUID feeAccountId) {
        LoanApprovalRequest req = new LoanApprovalRequest();
        req.setFeeSource(feeSource);
        req.setFeeAccountId(feeAccountId);
        return approveLoanRequest(requestId, approvedBy, req);
    }

    @Transactional
    public Loan approveLoanRequest(UUID requestId, UUID approvedBy, LoanApprovalRequest approvalDto) {
        LoanRequest request = loanRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan request not found"));

        if ("APPROVED".equals(request.getStatus()) || "REJECTED".equals(request.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request is already " + request.getStatus());
        }

        if (requireDocVerification() && request.getDocVerifiedAt() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Loan documents must be verified before approval");
        }
        if (requireAuditorReview() && request.getAuditedAt() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Auditor review must be completed before approval");
        }

        LoanType loanType = loanTypeRepository.findById(request.getLoanTypeId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Loan type not found"));

        String loanCategory = (loanType.getLoanCategory() != null && !loanType.getLoanCategory().isBlank())
                ? loanType.getLoanCategory() : "NORMAL";
        BigDecimal commissionRate = BigDecimal.ZERO;
        BigDecimal interestRate = BigDecimal.ZERO;

        if ("DUNIA".equalsIgnoreCase(loanCategory)) {
            commissionRate = loanType.getSavingInterestTax() != null ? loanType.getSavingInterestTax() : BigDecimal.ZERO;
            interestRate = BigDecimal.ZERO;
        } else {
            // Determine interest rate dynamically based on member profile (female vs male rate)
            Member member = memberRepository.findById(request.getMemberId()).orElse(null);
            if (member != null && Boolean.FALSE.equals(member.getIsMale()) && loanType.getFemaleInterestAmount() != null) {
                interestRate = loanType.getFemaleInterestAmount();
            } else if (loanType.getMaleInterestAmount() != null) {
                interestRate = loanType.getMaleInterestAmount();
            }
        }

        // Determine effective approved amount
        BigDecimal effectiveApprovedAmount = request.getRequestedAmount();
        if (approvalDto != null && approvalDto.getApprovedAmount() != null && approvalDto.getApprovedAmount().compareTo(BigDecimal.ZERO) > 0) {
            if (approvalDto.getApprovedAmount().compareTo(request.getRequestedAmount()) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Approved amount cannot exceed requested amount (" + request.getRequestedAmount() + " ETB)");
            }
            effectiveApprovedAmount = approvalDto.getApprovedAmount();
        }

        if (approvalLimitService != null && approvedBy != null) {
            approvalLimitService.validateLimit(approvedBy, com.example.ngrxcrud.api.model.ApprovalTransactionType.LOAN_APPROVE,
                    effectiveApprovedAmount, request.getId().toString(), "Loan Request");
        }

        // Update loan request status and approvedAmount
        request.setStatus("APPROVED");
        request.setApprovedBy(approvedBy);
        request.setApprovedAt(System.currentTimeMillis());
        request.setApprovedAmount(effectiveApprovedAmount);
        loanRequestRepository.save(request);

        BigDecimal principal = effectiveApprovedAmount;
        BigDecimal serviceFee = computeServiceFee(principal, loanType);
        BigDecimal insuranceFee = computeInsuranceFee(principal, loanType);
        BigDecimal transferFee = computeTransferFee(principal, loanType);
        BigDecimal totalFees = serviceFee.add(insuranceFee).add(transferFee);

        String feeMode = readSetting("loan_fee_deduction_mode");
        if (feeMode == null || feeMode.isBlank()) feeMode = "ON_DISBURSEMENT";

        boolean isDeductAtDisbursement = "ON_DISBURSEMENT".equalsIgnoreCase(feeMode)
                || "DEDUCT_FROM_PRINCIPAL".equalsIgnoreCase(feeMode);

        BigDecimal netDisbursed = isDeductAtDisbursement
                ? principal.subtract(totalFees).max(BigDecimal.ZERO)
                : principal;

        // Resolve sources with backward compatibility
        String srvSource = (approvalDto != null && approvalDto.getServiceFeeSource() != null && !approvalDto.getServiceFeeSource().isBlank())
                ? approvalDto.getServiceFeeSource()
                : (approvalDto != null ? approvalDto.getFeeSource() : null);
        UUID srvAccountId = (approvalDto != null && approvalDto.getServiceFeeAccountId() != null)
                ? approvalDto.getServiceFeeAccountId()
                : (approvalDto != null ? approvalDto.getFeeAccountId() : null);
        UUID srvSavingTypeId = approvalDto != null ? (approvalDto.getServiceFeeSavingTypeId() != null ? approvalDto.getServiceFeeSavingTypeId() : approvalDto.getServiceFeeSavingId()) : null;
        String srvRef = approvalDto != null ? approvalDto.getServiceFeeReferenceNo() : null;

        String insSource = (approvalDto != null && approvalDto.getInsuranceFeeSource() != null && !approvalDto.getInsuranceFeeSource().isBlank())
                ? approvalDto.getInsuranceFeeSource()
                : (approvalDto != null ? approvalDto.getFeeSource() : null);
        UUID insAccountId = (approvalDto != null && approvalDto.getInsuranceFeeAccountId() != null)
                ? approvalDto.getInsuranceFeeAccountId()
                : (approvalDto != null ? approvalDto.getFeeAccountId() : null);
        UUID insSavingTypeId = approvalDto != null ? (approvalDto.getInsuranceFeeSavingTypeId() != null ? approvalDto.getInsuranceFeeSavingTypeId() : approvalDto.getInsuranceFeeSavingId()) : null;
        String insRef = approvalDto != null ? approvalDto.getInsuranceFeeReferenceNo() : null;

        String trfSource = (approvalDto != null && approvalDto.getTransferFeeSource() != null && !approvalDto.getTransferFeeSource().isBlank())
                ? approvalDto.getTransferFeeSource()
                : (approvalDto != null ? approvalDto.getFeeSource() : null);
        UUID trfAccountId = (approvalDto != null && approvalDto.getTransferFeeAccountId() != null)
                ? approvalDto.getTransferFeeAccountId()
                : (approvalDto != null ? approvalDto.getFeeAccountId() : null);

        // Create loan record
        Loan loan = new Loan();
        loan.setLoanRequestId(requestId);
        loan.setMemberId(request.getMemberId());
        loan.setLoanTypeId(request.getLoanTypeId());
        loan.setRequestedAmount(request.getRequestedAmount());
        loan.setApprovedAmount(principal);
        loan.setInterestRate(interestRate);
        loan.setTermMonths(request.getRequestedMonths());
        loan.setLoanCategory(loanCategory);
        loan.setCommissionRate(commissionRate);
        loan.setServiceFee(serviceFee);
        loan.setInsuranceFee(insuranceFee);
        loan.setTransferFee(transferFee);
        loan.setNetDisbursedAmount(netDisbursed);
        loan.setFeeDeductionMode(feeMode);
        loan.setServiceFeeSource(srvSource);
        loan.setServiceFeeReferenceNo(srvRef);
        loan.setInsuranceFeeSource(insSource);
        loan.setInsuranceFeeReferenceNo(insRef);
        String calendarMode = readSetting("loan_amortization_calendar");
        if (calendarMode == null || calendarMode.isBlank()) {
            calendarMode = "GREGORIAN";
        }
        loan.setAmortizationCalendar(calendarMode);
        loan.setIsDisbursed(false);
        loan.setStatus("APPROVED");
        loan.setCreatedAt(System.currentTimeMillis());
        Loan savedLoan = loanRepository.save(loan);

        // If fee mode is ON_APPROVAL, handle separate payment collections
        if ("ON_APPROVAL".equalsIgnoreCase(feeMode)) {
            double srvAmt = serviceFee.doubleValue();
            double insAmt = insuranceFee.doubleValue();
            double trfAmt = transferFee.doubleValue();
            long now = System.currentTimeMillis();

            // Resolve specific saving types for fees
            UUID effectiveSrvSavingTypeId = "FROM_SAVING".equalsIgnoreCase(srvSource)
                    ? resolveSavingTypeId(request.getMemberId(), srvSavingTypeId) : null;
            UUID effectiveInsSavingTypeId = "FROM_SAVING".equalsIgnoreCase(insSource)
                    ? resolveSavingTypeId(request.getMemberId(), insSavingTypeId) : null;
            UUID effectiveTrfSavingTypeId = "FROM_SAVING".equalsIgnoreCase(trfSource)
                    ? resolveSavingTypeId(request.getMemberId(), null) : null;

            // Compute member balances by specific saving type
            java.util.Map<UUID, Double> memberBalancesBySavingType = new java.util.HashMap<>();
            for (Saving s : savingRepository.findByMemberId(request.getMemberId())) {
                if (s.getStatus() == SavingStatus.POSTED || s.getStatus() == null) {
                    if (s.getSavingType() != null && s.getSavingAmount() != null) {
                        memberBalancesBySavingType.merge(s.getSavingType(), s.getSavingAmount(), Double::sum);
                    }
                }
            }

            // Aggregate required amount per specific saving type
            java.util.Map<UUID, Double> requiredBySavingType = new java.util.HashMap<>();
            if ("FROM_SAVING".equalsIgnoreCase(srvSource) && srvAmt > 0 && effectiveSrvSavingTypeId != null) {
                requiredBySavingType.merge(effectiveSrvSavingTypeId, srvAmt, Double::sum);
            }
            if ("FROM_SAVING".equalsIgnoreCase(insSource) && insAmt > 0 && effectiveInsSavingTypeId != null) {
                requiredBySavingType.merge(effectiveInsSavingTypeId, insAmt, Double::sum);
            }
            if ("FROM_SAVING".equalsIgnoreCase(trfSource) && trfAmt > 0 && effectiveTrfSavingTypeId != null) {
                requiredBySavingType.merge(effectiveTrfSavingTypeId, trfAmt, Double::sum);
            }

            // Validate each specific saving type balance
            for (java.util.Map.Entry<UUID, Double> entry : requiredBySavingType.entrySet()) {
                UUID stId = entry.getKey();
                double needed = entry.getValue();
                double available = memberBalancesBySavingType.getOrDefault(stId, 0.0);
                if (available < needed) {
                    String stName = savingTypeRepository.findById(stId).map(SavingType::getName).orElse("selected saving type");
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Insufficient balance in \"" + stName + "\" (" + available + " ETB) to cover fee deduction of " + needed + " ETB");
                }
            }

            // Process Service Fee
            if (srvAmt > 0 && srvSource != null) {
                String feeRef = (srvRef != null && !srvRef.isBlank()) ? srvRef : "FEE-SRV-" + savedLoan.getId();
                UUID srvRevenueAccount = getServiceFeeAccount(loanType);
                if ("FROM_SAVING".equalsIgnoreCase(srvSource)) {
                    UUID savingAccountId = resolveSavingAccountId(request.getMemberId(), effectiveSrvSavingTypeId);
                    if (savingAccountId != null) {
                        journalEntryService.recordDebitEntry(savingAccountId, savedLoan.getId(), feeRef, now,
                                "Loan service fee payment (FROM_SAVING)", srvAmt);
                    }
                    if (srvRevenueAccount != null) {
                        journalEntryService.recordCreditEntry(srvRevenueAccount, savedLoan.getId(), feeRef, now,
                                "Loan service fee revenue", srvAmt);
                    }
                    if (effectiveSrvSavingTypeId != null && savingAccountId != null) {
                        Saving srvSaving = new Saving();
                        srvSaving.setMemberId(request.getMemberId());
                        srvSaving.setSavingAmount(-srvAmt);
                        srvSaving.setSavingDate(now);
                        srvSaving.setFtp(feeRef);
                        srvSaving.setSavingType(effectiveSrvSavingTypeId);
                        srvSaving.setAccountId(savingAccountId);
                        srvSaving.setRemark("Loan service fee payment for loan: " + savedLoan.getId());
                        srvSaving.setStatus(SavingStatus.POSTED);
                        srvSaving.setCreatedAt(now);
                        savingRepository.save(srvSaving);
                    }
                } else if ("FROM_BANK".equalsIgnoreCase(srvSource) && srvAccountId != null) {
                    journalEntryService.recordDebitEntry(srvAccountId, savedLoan.getId(), feeRef, now,
                            "Loan service fee payment (FROM_BANK)" + (srvRef != null && !srvRef.isBlank() ? " Ref: " + srvRef : ""), srvAmt);
                    if (srvRevenueAccount != null) {
                        journalEntryService.recordCreditEntry(srvRevenueAccount, savedLoan.getId(), feeRef, now,
                                "Loan service fee revenue", srvAmt);
                    }
                }
            }

            // Process Insurance Fee
            if (insAmt > 0 && insSource != null) {
                String feeRef = (insRef != null && !insRef.isBlank()) ? insRef : "FEE-INS-" + savedLoan.getId();
                UUID insRevenueAccount = getInsuranceFeeAccount(loanType);
                if ("FROM_SAVING".equalsIgnoreCase(insSource)) {
                    UUID savingAccountId = resolveSavingAccountId(request.getMemberId(), effectiveInsSavingTypeId);
                    if (savingAccountId != null) {
                        journalEntryService.recordDebitEntry(savingAccountId, savedLoan.getId(), feeRef, now,
                                "Loan insurance fee payment (FROM_SAVING)", insAmt);
                    }
                    if (insRevenueAccount != null) {
                        journalEntryService.recordCreditEntry(insRevenueAccount, savedLoan.getId(), feeRef, now,
                                "Loan insurance fee", insAmt);
                    }
                    if (effectiveInsSavingTypeId != null && savingAccountId != null) {
                        Saving insSaving = new Saving();
                        insSaving.setMemberId(request.getMemberId());
                        insSaving.setSavingAmount(-insAmt);
                        insSaving.setSavingDate(now);
                        insSaving.setFtp(feeRef);
                        insSaving.setSavingType(effectiveInsSavingTypeId);
                        insSaving.setAccountId(savingAccountId);
                        insSaving.setRemark("Loan insurance fee payment for loan: " + savedLoan.getId());
                        insSaving.setStatus(SavingStatus.POSTED);
                        insSaving.setCreatedAt(now);
                        savingRepository.save(insSaving);
                    }
                } else if ("FROM_BANK".equalsIgnoreCase(insSource) && insAccountId != null) {
                    journalEntryService.recordDebitEntry(insAccountId, savedLoan.getId(), feeRef, now,
                            "Loan insurance fee payment (FROM_BANK)" + (insRef != null && !insRef.isBlank() ? " Ref: " + insRef : ""), insAmt);
                    if (insRevenueAccount != null) {
                        journalEntryService.recordCreditEntry(insRevenueAccount, savedLoan.getId(), feeRef, now,
                                "Loan insurance fee", insAmt);
                    }
                }
            }

            // Process Transfer Fee (if applicable)
            if (trfAmt > 0 && trfSource != null) {
                String feeRef = "FEE-TRF-" + savedLoan.getId();
                UUID trfRevenueAccount = getTransferFeeAccount(loanType);
                if ("FROM_SAVING".equalsIgnoreCase(trfSource)) {
                    UUID savingAccountId = resolveSavingAccountId(request.getMemberId(), null);
                    UUID savingTypeId = resolveSavingTypeId(request.getMemberId(), null);
                    if (savingAccountId != null) {
                        journalEntryService.recordDebitEntry(savingAccountId, savedLoan.getId(), feeRef, now,
                                "Loan transfer fee payment (FROM_SAVING)", trfAmt);
                    }
                    if (trfRevenueAccount != null) {
                        journalEntryService.recordCreditEntry(trfRevenueAccount, savedLoan.getId(), feeRef, now,
                                "Loan transfer fee revenue", trfAmt);
                    }
                    if (savingTypeId != null && savingAccountId != null) {
                        Saving trfSaving = new Saving();
                        trfSaving.setMemberId(request.getMemberId());
                        trfSaving.setSavingAmount(-trfAmt);
                        trfSaving.setSavingDate(now);
                        trfSaving.setFtp(feeRef);
                        trfSaving.setSavingType(savingTypeId);
                        trfSaving.setAccountId(savingAccountId);
                        trfSaving.setRemark("Loan transfer fee payment for loan: " + savedLoan.getId());
                        trfSaving.setStatus(SavingStatus.POSTED);
                        trfSaving.setCreatedAt(now);
                        savingRepository.save(trfSaving);
                    }
                } else if ("FROM_BANK".equalsIgnoreCase(trfSource) && trfAccountId != null) {
                    journalEntryService.recordDebitEntry(trfAccountId, savedLoan.getId(), feeRef, now,
                            "Loan transfer fee payment (FROM_BANK)", trfAmt);
                    if (trfRevenueAccount != null) {
                        journalEntryService.recordCreditEntry(trfRevenueAccount, savedLoan.getId(), feeRef, now,
                                "Loan transfer fee revenue", trfAmt);
                    }
                }
            }
        }

        // Generate repayment schedule
        generateSchedule(savedLoan, interestRate, System.currentTimeMillis(), calendarMode);

        // Notify Requester
        notificationService.notifyUser(request.getRequestedBy(), "LOAN_APPROVED",
                "Loan request approved",
                "The loan request of " + request.getRequestedAmount() + " submitted by you was approved.",
                "LOAN", requestId);

        // Notify Disbursement Officers
        notificationService.notifyApprovers("LOAN_DISBURSE", "LOAN_READY_FOR_DISBURSEMENT",
                "Loan approved - ready for disbursement",
                "A loan of " + savedLoan.getApprovedAmount() + " ETB (Net payout: " + netDisbursed + " ETB) was approved and is ready to be disbursed.",
                "LOAN", savedLoan.getId());

        return savedLoan;
    }

    private void recordFeeCredits(LoanType loanType, UUID loanId, String ref, long now,
                                  double serviceFeeAmt, double insuranceFeeAmt, double transferFeeAmt) {
        if (serviceFeeAmt > 0) {
            UUID srvAccount = getServiceFeeAccount(loanType);
            if (srvAccount != null) {
                journalEntryService.recordCreditEntry(
                        srvAccount, loanId, ref, now, "Loan service fee revenue", serviceFeeAmt);
            }
        }
        if (insuranceFeeAmt > 0) {
            UUID insAccount = getInsuranceFeeAccount(loanType);
            if (insAccount != null) {
                journalEntryService.recordCreditEntry(
                        insAccount, loanId, ref, now, "Loan insurance fee", insuranceFeeAmt);
            }
        }
        if (transferFeeAmt > 0) {
            UUID trfAccount = getTransferFeeAccount(loanType);
            if (trfAccount != null) {
                journalEntryService.recordCreditEntry(
                        trfAccount, loanId, ref, now, "Loan transfer fee revenue", transferFeeAmt);
            }
        }
    }

    private UUID resolveSavingAccountId(UUID memberId, UUID explicitSavingTypeId) {
        if (explicitSavingTypeId != null) {
            Optional<SavingType> st = savingTypeRepository.findById(explicitSavingTypeId);
            if (st.isPresent() && st.get().getAccountId() != null) {
                return st.get().getAccountId();
            }
        }
        List<Saving> memberSavings = savingRepository.findByMemberId(memberId);
        for (Saving s : memberSavings) {
            if (s.getAccountId() != null) return s.getAccountId();
            if (s.getSavingType() != null) {
                Optional<SavingType> st = savingTypeRepository.findById(s.getSavingType());
                if (st.isPresent() && st.get().getAccountId() != null) {
                    return st.get().getAccountId();
                }
            }
        }
        for (SavingType st : savingTypeRepository.findAll()) {
            if (st.getIsMandatory() && st.getAccountId() != null) {
                return st.getAccountId();
            }
        }
        for (SavingType st : savingTypeRepository.findAll()) {
            if (st.getAccountId() != null) {
                return st.getAccountId();
            }
        }
        return null;
    }

    private UUID resolveSavingTypeId(UUID memberId, UUID explicitSavingTypeId) {
        if (explicitSavingTypeId != null) {
            return explicitSavingTypeId;
        }
        List<Saving> memberSavings = savingRepository.findByMemberId(memberId);
        for (Saving s : memberSavings) {
            if (s.getSavingType() != null) return s.getSavingType();
        }
        for (SavingType st : savingTypeRepository.findAll()) {
            if (st.getIsMandatory()) return st.getId();
        }
        return savingTypeRepository.findAll().stream().findFirst().map(SavingType::getId).orElse(null);
    }

    /**
     * Rejects a loan request.
     */
    @Transactional
    public LoanRequest rejectLoanRequest(UUID requestId, UUID rejectedBy) {
        LoanRequest request = loanRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan request not found"));

        if ("APPROVED".equals(request.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Approved requests cannot be rejected");
        }

        request.setStatus("REJECTED");
        request.setRejectedBy(rejectedBy);
        request.setRejectedAt(System.currentTimeMillis());
        LoanRequest saved = loanRequestRepository.save(request);

        notificationService.notifyUser(saved.getRequestedBy(), "LOAN_REJECTED",
                "Loan request rejected",
                "The loan request of " + saved.getRequestedAmount() + " submitted by you was rejected.",
                "LOAN", requestId);

        return saved;
    }

    // ─── Loan Request Reversals ───────────────────────────────────────────────

    @Transactional
    public LoanRequest reverseLoanRequestStage(UUID requestId, UUID userId, String reason) {
        LoanRequest request = loanRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan request not found"));

        switch (request.getStatus()) {
            case "APPROVED":
                return reverseApproval(requestId, userId, reason);
            case "AUDITED":
                return reverseAudit(requestId, userId, reason);
            case "DOC_VERIFIED":
                return reverseDocVerification(requestId, userId, reason);
            case "REJECTED":
                return reverseRejection(requestId, userId, reason);
            default:
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Cannot reverse loan request in status: " + request.getStatus());
        }
    }

    @Transactional
    public LoanRequest reverseApproval(UUID requestId, UUID userId, String reason) {
        LoanRequest request = loanRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan request not found"));

        if (!"APPROVED".equals(request.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only APPROVED requests can have approval reversed");
        }

        // Find associated loan
        Optional<Loan> loanOpt = loanRepository.findByLoanRequestId(requestId);
        if (loanOpt.isPresent()) {
            Loan loan = loanOpt.get();
            if (Boolean.TRUE.equals(loan.getIsDisbursed())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Cannot reverse approval: loan has already been disbursed. Please reverse disbursement first.");
            }

            // If ON_APPROVAL fees were collected, clean up journal entries and reverse fee savings deductions
            if ("ON_APPROVAL".equalsIgnoreCase(loan.getFeeDeductionMode())) {
                journalEntryService.deleteEntriesByTargetId(loan.getId());

                List<Saving> memberSavings = savingRepository.findByMemberId(request.getMemberId());
                List<Saving> feeSavingsToDelete = new ArrayList<>();
                for (Saving s : memberSavings) {
                    if (s.getFtp() != null && s.getFtp().contains(loan.getId().toString())) {
                        feeSavingsToDelete.add(s);
                    } else if (s.getRemark() != null && s.getRemark().contains(loan.getId().toString())) {
                        feeSavingsToDelete.add(s);
                    }
                }
                if (!feeSavingsToDelete.isEmpty()) {
                    savingRepository.deleteAll(feeSavingsToDelete);
                }
            }

            // Clear provisional schedules and delete loan record
            loanScheduleRepository.deleteByLoanId(loan.getId());
            loanRepository.delete(loan);
        }

        // Determine prior status
        String priorStatus = "PENDING";
        if (requireAuditorReview() && request.getAuditedAt() != null) {
            priorStatus = "AUDITED";
        } else if (requireDocVerification() && request.getDocVerifiedAt() != null) {
            priorStatus = "DOC_VERIFIED";
        }

        // Capture prior state for audit log
        Map<String, Object> oldVal = new LinkedHashMap<>();
        oldVal.put("status", "APPROVED");
        oldVal.put("approvedAmount", request.getApprovedAmount() != null ? request.getApprovedAmount() : request.getRequestedAmount());
        oldVal.put("approvedBy", request.getApprovedBy());
        oldVal.put("requestedAmount", request.getRequestedAmount());
        oldVal.put("memberId", request.getMemberId());

        request.setStatus(priorStatus);
        request.setApprovedBy(null);
        request.setApprovedAt(null);
        request.setApprovedAmount(null);
        LoanRequest saved = loanRequestRepository.save(request);

        Map<String, Object> newVal = new LinkedHashMap<>();
        newVal.put("status", priorStatus);
        newVal.put("reason", reason != null ? reason : "N/A");
        newVal.put("reversedBy", userId);

        String noteText = (reason != null && !reason.isBlank()) ? " (Reason: " + reason + ")" : "";
        notificationService.notifyUser(saved.getRequestedBy(), "LOAN_APPROVAL_REVERSED",
                "Loan approval reversed",
                "The approval of your loan request of " + saved.getRequestedAmount() + " ETB was reversed back to " + priorStatus + "." + noteText,
                "LOAN", requestId);

        if (auditService != null) {
            String memberName = memberRepository.findById(saved.getMemberId()).map(Member::getFullName).orElse(saved.getMemberId().toString());
            auditService.log("REVERSE", "LOAN", "LoanRequest", saved.getId().toString(),
                    "Reversed loan approval back to " + priorStatus + " for member " + memberName +
                            " (Requested: " + saved.getRequestedAmount() + " ETB)" + noteText,
                    oldVal, newVal);
        }

        return saved;
    }

    @Transactional
    public LoanRequest reverseAudit(UUID requestId, UUID userId, String reason) {
        LoanRequest request = loanRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan request not found"));

        if (!"AUDITED".equals(request.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only AUDITED requests can have audit review reversed");
        }

        Map<String, Object> oldVal = new LinkedHashMap<>();
        oldVal.put("status", "AUDITED");
        oldVal.put("auditedBy", request.getAuditedBy());
        oldVal.put("auditedAt", request.getAuditedAt());
        oldVal.put("auditNote", request.getAuditNote());

        String priorStatus = (requireDocVerification() && request.getDocVerifiedAt() != null) ? "DOC_VERIFIED" : "PENDING";
        request.setStatus(priorStatus);
        request.setAuditedBy(null);
        request.setAuditedAt(null);
        request.setAuditNote(null);
        LoanRequest saved = loanRequestRepository.save(request);

        Map<String, Object> newVal = new LinkedHashMap<>();
        newVal.put("status", priorStatus);
        newVal.put("reason", reason != null ? reason : "N/A");

        String noteText = (reason != null && !reason.isBlank()) ? " (Reason: " + reason + ")" : "";
        notificationService.notifyUser(saved.getRequestedBy(), "LOAN_AUDIT_REVERSED",
                "Loan audit review reversed",
                "The audit review for your loan request was reversed back to " + priorStatus + "." + noteText,
                "LOAN", requestId);

        if (auditService != null) {
            String memberName = memberRepository.findById(saved.getMemberId()).map(Member::getFullName).orElse(saved.getMemberId().toString());
            auditService.log("REVERSE", "LOAN", "LoanRequest", saved.getId().toString(),
                    "Reversed loan auditor review back to " + priorStatus + " for member " + memberName + noteText,
                    oldVal, newVal);
        }

        return saved;
    }

    @Transactional
    public LoanRequest reverseDocVerification(UUID requestId, UUID userId, String reason) {
        LoanRequest request = loanRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan request not found"));

        if (!"DOC_VERIFIED".equals(request.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only DOC_VERIFIED requests can have verification reversed");
        }

        Map<String, Object> oldVal = new LinkedHashMap<>();
        oldVal.put("status", "DOC_VERIFIED");
        oldVal.put("docVerifiedBy", request.getDocVerifiedBy());
        oldVal.put("docVerifiedAt", request.getDocVerifiedAt());

        request.setStatus("PENDING");
        request.setDocVerifiedBy(null);
        request.setDocVerifiedAt(null);
        request.setDocVerificationNote(null);
        LoanRequest saved = loanRequestRepository.save(request);

        Map<String, Object> newVal = new LinkedHashMap<>();
        newVal.put("status", "PENDING");
        newVal.put("reason", reason != null ? reason : "N/A");

        String noteText = (reason != null && !reason.isBlank()) ? " (Reason: " + reason + ")" : "";
        notificationService.notifyUser(saved.getRequestedBy(), "LOAN_DOC_VERIFICATION_REVERSED",
                "Document verification reversed",
                "Document verification for your loan request was reversed back to PENDING." + noteText,
                "LOAN", requestId);

        if (auditService != null) {
            String memberName = memberRepository.findById(saved.getMemberId()).map(Member::getFullName).orElse(saved.getMemberId().toString());
            auditService.log("REVERSE", "LOAN", "LoanRequest", saved.getId().toString(),
                    "Reversed loan document verification back to PENDING for member " + memberName + noteText,
                    oldVal, newVal);
        }

        return saved;
    }

    @Transactional
    public LoanRequest reverseRejection(UUID requestId, UUID userId, String reason) {
        LoanRequest request = loanRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan request not found"));

        if (!"REJECTED".equals(request.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only REJECTED requests can be reopened");
        }

        Map<String, Object> oldVal = new LinkedHashMap<>();
        oldVal.put("status", "REJECTED");
        oldVal.put("rejectedBy", request.getRejectedBy());
        oldVal.put("rejectedAt", request.getRejectedAt());

        String priorStatus = "PENDING";
        if (requireAuditorReview() && request.getAuditedAt() != null) {
            priorStatus = "AUDITED";
        } else if (requireDocVerification() && request.getDocVerifiedAt() != null) {
            priorStatus = "DOC_VERIFIED";
        }

        request.setStatus(priorStatus);
        request.setRejectedBy(null);
        request.setRejectedAt(null);
        LoanRequest saved = loanRequestRepository.save(request);

        Map<String, Object> newVal = new LinkedHashMap<>();
        newVal.put("status", priorStatus);
        newVal.put("reason", reason != null ? reason : "N/A");

        String noteText = (reason != null && !reason.isBlank()) ? " (Reason: " + reason + ")" : "";
        notificationService.notifyUser(saved.getRequestedBy(), "LOAN_REOPENED",
                "Loan request rejection reversed",
                "Your rejected loan request was reopened and returned to " + priorStatus + "." + noteText,
                "LOAN", requestId);

        if (auditService != null) {
            String memberName = memberRepository.findById(saved.getMemberId()).map(Member::getFullName).orElse(saved.getMemberId().toString());
            auditService.log("REVERSE", "LOAN", "LoanRequest", saved.getId().toString(),
                    "Reopened rejected loan request back to " + priorStatus + " for member " + memberName + noteText,
                    oldVal, newVal);
        }

        return saved;
    }

    private void generateSchedule(Loan loan, BigDecimal annualInterestRate, long startTimestamp, String calendarMode) {
        BigDecimal principal = loan.getApprovedAmount();
        int months = loan.getTermMonths();
        if (months <= 0) months = 1;

        LoanType loanType = loanTypeRepository.findById(loan.getLoanTypeId()).orElse(null);
        String loanCategory = (loan.getLoanCategory() != null && !loan.getLoanCategory().isBlank())
                ? loan.getLoanCategory()
                : ((loanType != null && loanType.getLoanCategory() != null) ? loanType.getLoanCategory() : "NORMAL");
        loan.setLoanCategory(loanCategory);

        boolean isDunia = "DUNIA".equalsIgnoreCase(loanCategory);

        // Fiscal year closer setting (defaults to July 8)
        int closerMonth = 7;
        int closerDay = 8;
        String closerMonthStr = readSetting("loan_accounting_period_closer_month");
        if (closerMonthStr != null && !closerMonthStr.isBlank()) {
            try { closerMonth = Integer.parseInt(closerMonthStr.trim()); } catch (Exception ignored) {}
        }
        String closerDayStr = readSetting("loan_accounting_period_closer_day");
        if (closerDayStr != null && !closerDayStr.isBlank()) {
            try { closerDay = Integer.parseInt(closerDayStr.trim()); } catch (Exception ignored) {}
        }
        int currentYear = LocalDate.now().getYear();
        int safeCloserDay = Math.min(closerDay, YearMonth.of(currentYear, closerMonth).lengthOfMonth());
        LocalDate closerDate = LocalDate.of(currentYear, closerMonth, safeCloserDay);

        BigDecimal shortTermAccumulator = BigDecimal.ZERO;
        BigDecimal longTermAccumulator = BigDecimal.ZERO;

        // Variables for DUNIA
        BigDecimal commissionRate = BigDecimal.ZERO;
        BigDecimal monthlyPrincipalDunia = BigDecimal.ZERO;
        BigDecimal monthlyCommissionDunia = BigDecimal.ZERO;
        BigDecimal remainingPrincipal = principal;
        BigDecimal remainingCommission = BigDecimal.ZERO;

        // Variables for NORMAL
        double monthlyInterestRate = 0.0;
        BigDecimal monthlyPaymentNormal = BigDecimal.ZERO;

        if (isDunia) {
            commissionRate = (loanType != null && loanType.getSavingInterestTax() != null)
                    ? loanType.getSavingInterestTax()
                    : (loan.getCommissionRate() != null ? loan.getCommissionRate() : BigDecimal.ZERO);
            loan.setCommissionRate(commissionRate);

            double loanAmt = principal.doubleValue();
            double commPct = commissionRate.doubleValue() / 100.0;
            double totalCommissionVal = Math.max(0.0, loanAmt * commPct);
            remainingCommission = BigDecimal.valueOf(totalCommissionVal).setScale(2, RoundingMode.HALF_UP);

            monthlyPrincipalDunia = principal.divide(BigDecimal.valueOf(months), 2, RoundingMode.HALF_UP);
            monthlyCommissionDunia = remainingCommission.divide(BigDecimal.valueOf(months), 2, RoundingMode.HALF_UP);
        } else {
            BigDecimal effRate = annualInterestRate;
            if (effRate == null || effRate.compareTo(BigDecimal.ZERO) <= 0) {
                if (loanType != null) {
                    Member member = memberRepository.findById(loan.getMemberId()).orElse(null);
                    if (member != null && Boolean.FALSE.equals(member.getIsMale()) && loanType.getFemaleInterestAmount() != null) {
                        effRate = loanType.getFemaleInterestAmount();
                    } else if (loanType.getMaleInterestAmount() != null) {
                        effRate = loanType.getMaleInterestAmount();
                    }
                }
            }
            if (effRate == null) effRate = BigDecimal.ZERO;

            double loanAmt = principal.doubleValue();
            monthlyInterestRate = (effRate.doubleValue() / 12.0) / 100.0;
            double totalPaymentVal;
            if (monthlyInterestRate > 0.0) {
                double pow = 1.0 - Math.pow(1.0 + monthlyInterestRate, -months);
                totalPaymentVal = (monthlyInterestRate * loanAmt) / pow;
            } else {
                totalPaymentVal = loanAmt / months;
            }
            monthlyPaymentNormal = BigDecimal.valueOf(totalPaymentVal).setScale(2, RoundingMode.HALF_UP);
        }

        long now = System.currentTimeMillis();
        List<LoanSchedule> schedules = new ArrayList<>();

        LocalDate startDate = Instant.ofEpochMilli(startTimestamp).atZone(ZoneId.systemDefault()).toLocalDate();
        boolean isEthiopian = "ETHIOPIAN".equalsIgnoreCase(calendarMode);

        // Ethiopian calendar tracking
        EthiopianCalendarUtil.EthiopianDate ethStart = EthiopianCalendarUtil.gregorianToEthiopian(startDate);
        int currEthYear = ethStart.getYear();
        int currEthMonth = ethStart.getMonth();
        int currEthDay = Math.min(ethStart.getDay(), 30);
        if (currEthMonth >= 13) {
            currEthMonth = 0;
            currEthYear++;
        }

        // Gregorian tracking
        int gregTargetDay = startDate.getDayOfMonth();

        for (int i = 1; i <= months; i++) {
            long dueDateMs;
            String ethDueDateStr;
            LocalDate dueLocalDate;

            if (isEthiopian) {
                // Ethiopian calendar: payment starts 30 days after disbursement (the next month).
                // All 12 regular months have 30 days. The 13th month (Pagume) is skipped with no payment.
                currEthMonth++;
                if (currEthMonth > 12) {
                    currEthMonth = 1;
                    currEthYear++;
                }

                dueLocalDate = EthiopianCalendarUtil.ethiopianToGregorian(currEthYear, currEthMonth, currEthDay);
                dueDateMs = dueLocalDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
                ethDueDateStr = new EthiopianCalendarUtil.EthiopianDate(currEthYear, currEthMonth, currEthDay).format();
            } else {
                // Gregorian calendar rules:
                // - Days 1 to 28: repayment on the same day every month
                // - Day 30: February overflows to March 2 (or 1/3), March 30 regular payment continues
                // - Day 31: 30-day months overflow to 1st of next month; next month also has regular payment on 31
                YearMonth ym = YearMonth.from(startDate).plusMonths(i);
                if (gregTargetDay > ym.lengthOfMonth()) {
                    int overflowDays = gregTargetDay - ym.lengthOfMonth();
                    dueLocalDate = ym.plusMonths(1).atDay(overflowDays);
                } else {
                    dueLocalDate = ym.atDay(gregTargetDay);
                }

                dueDateMs = dueLocalDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
                EthiopianCalendarUtil.EthiopianDate ethD = EthiopianCalendarUtil.gregorianToEthiopian(dueLocalDate);
                ethDueDateStr = ethD.format();
            }

            BigDecimal principalForThis;
            BigDecimal interestForThis;

            if (isDunia) {
                principalForThis = (i == months) ? remainingPrincipal : monthlyPrincipalDunia;
                interestForThis = (i == months) ? remainingCommission : monthlyCommissionDunia;
                remainingPrincipal = remainingPrincipal.subtract(principalForThis).max(BigDecimal.ZERO);
                remainingCommission = remainingCommission.subtract(interestForThis).max(BigDecimal.ZERO);
            } else {
                interestForThis = remainingPrincipal.multiply(BigDecimal.valueOf(monthlyInterestRate)).setScale(2, RoundingMode.HALF_UP);
                if (i == months) {
                    principalForThis = remainingPrincipal;
                } else {
                    principalForThis = monthlyPaymentNormal.subtract(interestForThis).setScale(2, RoundingMode.HALF_UP);
                    if (principalForThis.compareTo(remainingPrincipal) > 0) {
                        principalForThis = remainingPrincipal;
                    }
                }
                remainingPrincipal = remainingPrincipal.subtract(principalForThis).max(BigDecimal.ZERO);
            }

            BigDecimal total = principalForThis.add(interestForThis).setScale(2, RoundingMode.HALF_UP);

            if (!dueLocalDate.isAfter(closerDate)) {
                shortTermAccumulator = shortTermAccumulator.add(principalForThis);
            } else {
                longTermAccumulator = longTermAccumulator.add(principalForThis);
            }

            LoanSchedule schedule = new LoanSchedule();
            schedule.setLoanId(loan.getId());
            schedule.setInstallmentNo(i);
            schedule.setDueDate(dueDateMs);
            schedule.setEthiopianDueDate(ethDueDateStr);
            schedule.setPrincipalAmount(principalForThis);
            schedule.setInterestAmount(interestForThis);
            schedule.setTotalAmount(total);
            schedule.setPaidAmount(BigDecimal.ZERO);
            schedule.setStatus("PENDING");
            schedule.setCreatedAt(now);

            schedules.add(schedule);
        }

        loan.setShortTermAmount(shortTermAccumulator);
        loan.setLongTermAmount(longTermAccumulator);
        loanRepository.save(loan);

        loanScheduleRepository.saveAll(schedules);
    }

    // ─── Disbursement ─────────────────────────────────────────────────────────

    @Transactional
    public Loan disburseLoan(UUID loanId, UUID cashAccountId, String referenceNo) {
        return disburseLoan(loanId, cashAccountId, referenceNo, null, null);
    }

    @Transactional
    public Loan disburseLoan(UUID loanId, UUID cashAccountId, String referenceNo, String feeSource, UUID feeAccountId) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan not found"));

        if (!"APPROVED".equals(loan.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Loan must be in APPROVED status to disburse");
        }
        if (Boolean.TRUE.equals(loan.getIsDisbursed())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Loan already disbursed");
        }

        UUID currentUserId = SecurityUtil.currentUserId();
        if (approvalLimitService != null && currentUserId != null) {
            BigDecimal disburseAmount = loan.getApprovedAmount() != null ? loan.getApprovedAmount() : BigDecimal.ZERO;
            approvalLimitService.validateLimit(currentUserId,
                    com.example.ngrxcrud.api.model.ApprovalTransactionType.LOAN_DISBURSE,
                    disburseAmount, loan.getId().toString(), referenceNo);
        }

        LoanType loanType = loanTypeRepository.findById(loan.getLoanTypeId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Loan type not found"));

        long now = System.currentTimeMillis();

        // Update loan
        loan.setIsDisbursed(true);
        loan.setStatus("ACTIVE");
        loan.setDisbursementDate(now);

        // Ensure amortization calendar is set on the loan
        String calendarMode = loan.getAmortizationCalendar();
        if (calendarMode == null || calendarMode.isBlank()) {
            calendarMode = readSetting("loan_amortization_calendar");
            if (calendarMode == null || calendarMode.isBlank()) {
                calendarMode = "GREGORIAN";
            }
            loan.setAmortizationCalendar(calendarMode);
        }

        // Clear provisional schedule and regenerate based on actual disbursement date & calendar
        loanScheduleRepository.deleteByLoanId(loanId);
        BigDecimal rate = loan.getInterestRate() != null ? loan.getInterestRate() : BigDecimal.ZERO;
        generateSchedule(loan, rate, now, calendarMode);

        // Record loan transaction
        LoanTransaction txn = new LoanTransaction();
        txn.setLoanId(loanId);
        txn.setTransactionType("DISBURSEMENT");
        txn.setAmount(loan.getApprovedAmount());
        txn.setPrincipalPortion(loan.getApprovedAmount());
        txn.setInterestPortion(BigDecimal.ZERO);
        txn.setPenaltyPortion(BigDecimal.ZERO);
        txn.setReferenceNo(referenceNo);
        txn.setCreatedAt(now);
        loanTransactionRepository.save(txn);

        // Journal entries
        UUID principalAccountId = "LongTerm".equals(loanType.getLoanTerm())
                ? loanType.getLongTermPrincipalAccount()
                : loanType.getShortTermPrincipalAccount();

        UUID shortTermAcc = loanType.getShortTermPrincipalAccount();
        UUID longTermAcc = loanType.getLongTermPrincipalAccount();
        double shortAmt = loan.getShortTermAmount() != null ? loan.getShortTermAmount().doubleValue() : 0.0;
        double longAmt = loan.getLongTermAmount() != null ? loan.getLongTermAmount().doubleValue() : 0.0;

        double principalAmt = loan.getApprovedAmount().doubleValue();
        double serviceFeeAmt = loan.getServiceFee() != null ? loan.getServiceFee().doubleValue() : 0.0;
        double insuranceFeeAmt = loan.getInsuranceFee() != null ? loan.getInsuranceFee().doubleValue() : 0.0;
        double transferFeeAmt = loan.getTransferFee() != null ? loan.getTransferFee().doubleValue() : 0.0;
        double totalFees = serviceFeeAmt + insuranceFeeAmt + transferFeeAmt;

        String feeMode = loan.getFeeDeductionMode() != null ? loan.getFeeDeductionMode() : "ON_DISBURSEMENT";
        boolean feeCollectedAtApproval = "ON_APPROVAL".equalsIgnoreCase(feeMode);

        String effectiveFeeSource = (feeSource != null && !feeSource.isBlank()) ? feeSource : "FROM_DISBURSED_AMOUNT";
        String ref = referenceNo != null ? referenceNo : "DISB-" + loanId;

        // Debit: loan principal asset account(s) - split by short-term and long-term if configured
        if (shortAmt > 0 && shortTermAcc != null && longAmt > 0 && longTermAcc != null) {
            journalEntryService.recordDebitEntry(
                    shortTermAcc,
                    loanId,
                    ref + "-ST",
                    now,
                    "Loan disbursement short-term principal",
                    shortAmt);
            journalEntryService.recordDebitEntry(
                    longTermAcc,
                    loanId,
                    ref + "-LT",
                    now,
                    "Loan disbursement long-term principal",
                    longAmt);
        } else {
            UUID targetAcc = (shortAmt > 0 && shortTermAcc != null) ? shortTermAcc
                    : (longTermAcc != null ? longTermAcc : principalAccountId);
            if (targetAcc == null) targetAcc = principalAccountId;
            journalEntryService.recordDebitEntry(
                    targetAcc,
                    loanId,
                    ref,
                    now,
                    "Loan disbursement principal",
                    principalAmt);
        }

        if (feeCollectedAtApproval) {
            // Fees were already paid/deducted at approval. Disburse full principal payout.
            journalEntryService.recordCreditEntry(
                    cashAccountId,
                    loanId,
                    ref,
                    now,
                    "Loan disbursement payout",
                    principalAmt);
            loan.setNetDisbursedAmount(loan.getApprovedAmount());
        } else {
            // Fee deduction / payment mode at disbursement
            if ("FROM_BANK".equalsIgnoreCase(effectiveFeeSource) || "FROM_SAVING".equalsIgnoreCase(effectiveFeeSource)) {
                // Full principal paid out to member
                journalEntryService.recordCreditEntry(
                        cashAccountId,
                        loanId,
                        ref,
                        now,
                        "Loan disbursement payout",
                        principalAmt);
                loan.setNetDisbursedAmount(loan.getApprovedAmount());

                // Fees debited separately from specified account (or default cashAccountId)
                if (totalFees > 0) {
                    UUID payingFeeAccount = (feeAccountId != null) ? feeAccountId : cashAccountId;
                    journalEntryService.recordDebitEntry(
                            payingFeeAccount,
                            loanId,
                            ref + "-FEE",
                            now,
                            "Loan fee collection (" + effectiveFeeSource + ")",
                            totalFees);

                    // Credit fee income / reserve accounts
                    recordFeeCredits(loanType, loanId, ref, now, serviceFeeAmt, insuranceFeeAmt, transferFeeAmt);
                }
            } else {
                // Default: FROM_DISBURSED_AMOUNT (deduct fees directly from disbursement net payout)
                double netCashOut = Math.max(0.0, principalAmt - totalFees);
                loan.setNetDisbursedAmount(BigDecimal.valueOf(netCashOut));

                if (netCashOut > 0) {
                    journalEntryService.recordCreditEntry(
                            cashAccountId,
                            loanId,
                            ref,
                            now,
                            "Loan disbursement payout",
                            netCashOut);
                }

                // Credit fee income / reserve accounts
                if (totalFees > 0) {
                    recordFeeCredits(loanType, loanId, ref, now, serviceFeeAmt, insuranceFeeAmt, transferFeeAmt);
                }
            }
        }

        UUID requestedBy = null;
        UUID approvedBy = null;
        if (loan.getLoanRequestId() != null) {
            LoanRequest req = loanRequestRepository.findById(loan.getLoanRequestId()).orElse(null);
            if (req != null) {
                requestedBy = req.getRequestedBy();
                approvedBy = req.getApprovedBy();
            }
        }

        // Notify requester
        notificationService.notifyUser(requestedBy, "LOAN_DISBURSED",
                "Loan disbursed",
                "The loan of " + loan.getApprovedAmount() + " was disbursed successfully.",
                "LOAN", loanId);

        // Notify loan approver
        notificationService.notifyUser(approvedBy, "LOAN_DISBURSED",
                "Loan disbursed",
                "The loan of " + loan.getApprovedAmount() + " approved by you has been disbursed.",
                "LOAN", loanId);

        // Notify loan officers
        notificationService.notifyApprovers("LOAN_APPROVE", "LOAN_DISBURSED",
                "Loan disbursed",
                "Loan of " + loan.getApprovedAmount() + " has been disbursed.",
                "LOAN", loanId);

        return loan;
    }

    @Transactional
    public Loan reverseDisbursement(UUID loanId, UUID userId, String reason) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan not found"));

        if (!Boolean.TRUE.equals(loan.getIsDisbursed())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only disbursed loans can have disbursement reversed");
        }

        // Safety check: ensure no repayments have been made
        boolean hasPaidInstallment = loanScheduleRepository.findByLoanIdOrderByInstallmentNo(loanId).stream()
                .anyMatch(s -> s.getPaidAmount() != null && s.getPaidAmount().compareTo(BigDecimal.ZERO) > 0);
        boolean hasRepaymentTxn = loanTransactionRepository.findByLoanId(loanId).stream()
                .anyMatch(t -> "REPAYMENT".equalsIgnoreCase(t.getTransactionType()));

        if (hasPaidInstallment || hasRepaymentTxn) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cannot reverse disbursement: repayments have already been recorded for this loan. Please reverse all repayments first.");
        }

        // Delete disbursement transactions
        loanTransactionRepository.deleteByLoanIdAndTransactionType(loanId, "DISBURSEMENT");

        // Clean up disbursement journal entries.
        List<JournalEntry> entries = journalEntryRepository.findByTargetId(loanId);
        List<JournalEntry> toDelete = new ArrayList<>();
        for (JournalEntry e : entries) {
            String desc = e.getDescription() != null ? e.getDescription() : "";
            String ftp = e.getFtp() != null ? e.getFtp() : "";
            if (desc.startsWith("Loan disbursement") || desc.startsWith("Loan fee collection") || ftp.startsWith("DISB-")) {
                toDelete.add(e);
            } else if (!"ON_APPROVAL".equalsIgnoreCase(loan.getFeeDeductionMode())) {
                toDelete.add(e);
            }
        }
        journalEntryRepository.deleteAll(toDelete);

        // Clear active disbursement schedules and regenerate provisional schedules based on approval
        loanScheduleRepository.deleteByLoanId(loanId);

        Map<String, Object> oldVal = new LinkedHashMap<>();
        oldVal.put("id", loan.getId());
        oldVal.put("memberId", loan.getMemberId());
        oldVal.put("status", "DISBURSED");
        oldVal.put("isDisbursed", true);
        oldVal.put("approvedAmount", loan.getApprovedAmount());
        oldVal.put("disbursementDate", loan.getDisbursementDate());
        oldVal.put("loanRequestId", loan.getLoanRequestId());

        loan.setIsDisbursed(false);
        loan.setStatus("APPROVED");
        loan.setDisbursementDate(null);
        Loan savedLoan = loanRepository.save(loan);

        Map<String, Object> newVal = new LinkedHashMap<>();
        newVal.put("id", savedLoan.getId());
        newVal.put("memberId", savedLoan.getMemberId());
        newVal.put("status", "APPROVED");
        newVal.put("isDisbursed", false);
        newVal.put("disbursementDate", null);
        newVal.put("reason", reason != null ? reason : "N/A");
        newVal.put("reversedBy", userId);

        String calendarMode = savedLoan.getAmortizationCalendar() != null
                ? savedLoan.getAmortizationCalendar()
                : readSetting("loan_amortization_calendar");
        if (calendarMode == null || calendarMode.isBlank()) calendarMode = "GREGORIAN";
        generateSchedule(savedLoan, savedLoan.getInterestRate(), savedLoan.getCreatedAt(), calendarMode);

        // Notifications
        String noteText = (reason != null && !reason.isBlank()) ? " (Reason: " + reason + ")" : "";
        notificationService.notifyUser(savedLoan.getMemberId(), "LOAN_DISBURSEMENT_REVERSED",
                "Loan disbursement reversed",
                "The disbursement for your loan of " + savedLoan.getApprovedAmount() + " ETB was reversed back to APPROVED." + noteText,
                "LOAN", loanId);

        if (savedLoan.getLoanRequestId() != null) {
            loanRequestRepository.findById(savedLoan.getLoanRequestId()).ifPresent(req -> {
                notificationService.notifyUser(req.getApprovedBy(), "LOAN_DISBURSEMENT_REVERSED",
                        "Loan disbursement reversed",
                        "Disbursement for loan (Request " + req.getId() + ") was reversed back to APPROVED." + noteText,
                        "LOAN", loanId);
            });
        }

        if (auditService != null) {
            String memberName = memberRepository.findById(savedLoan.getMemberId()).map(Member::getFullName).orElse(savedLoan.getMemberId().toString());
            auditService.log("REVERSE", "LOAN", "Loan", savedLoan.getId().toString(),
                    "Reversed loan disbursement back to APPROVED for member " + memberName +
                            " (Amount: " + savedLoan.getApprovedAmount() + " ETB)" + noteText,
                    oldVal, newVal);
        }

        return savedLoan;
    }

    // ─── Loan Penalty Recalculation ───────────────────────────────────────────

    @Transactional
    public List<LoanSchedule> recalculateLoanPenalty(UUID loanId, Long referenceDate) {
        loanRepository.findById(loanId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan not found"));

        List<LoanSchedule> schedules = loanScheduleRepository.findByLoanIdOrderByInstallmentNo(loanId);
        long refTime = (referenceDate != null && referenceDate > 0) ? referenceDate : System.currentTimeMillis();

        loanPenaltyCalculatorService.recalculate(schedules, refTime);
        return loanScheduleRepository.saveAll(schedules);
    }

    // ─── Due Amounts ──────────────────────────────────────────────────────────

    public BigDecimal getDueAmount(UUID loanId) {
        Map<String, Object> breakdown = getDueBreakdown(loanId);
        return (BigDecimal) breakdown.get("totalDue");
    }

    public Map<String, Object> getDueBreakdown(UUID loanId) {
        long now = System.currentTimeMillis();
        List<LoanSchedule> schedules = recalculateLoanPenalty(loanId, now);

        BigDecimal principalDue = BigDecimal.ZERO;
        BigDecimal interestDue = BigDecimal.ZERO;
        BigDecimal penaltyDue = BigDecimal.ZERO;
        BigDecimal interestOfInterestDue = BigDecimal.ZERO;
        int overdueCount = 0;

        for (LoanSchedule s : schedules) {
            if ("PAID".equalsIgnoreCase(s.getStatus())) continue;
            if (s.getDueDate() <= now) {
                overdueCount++;

                BigDecimal paid = s.getPaidAmount() != null ? s.getPaidAmount() : BigDecimal.ZERO;
                BigDecimal interestPaidPortion = paid.min(s.getInterestAmount());
                BigDecimal principalPaidPortion = paid.subtract(interestPaidPortion);

                BigDecimal remainingInterest = s.getInterestAmount().subtract(interestPaidPortion).max(BigDecimal.ZERO);
                BigDecimal remainingPrincipal = s.getPrincipalAmount().subtract(principalPaidPortion).max(BigDecimal.ZERO);

                BigDecimal penAmount = s.getPenaltyAmount() != null ? s.getPenaltyAmount() : BigDecimal.ZERO;
                BigDecimal intOfIntAmount = s.getInterestOfInterestAmount() != null ? s.getInterestOfInterestAmount() : BigDecimal.ZERO;
                BigDecimal paidPen = s.getPaidPenaltyAmount() != null ? s.getPaidPenaltyAmount() : BigDecimal.ZERO;
                BigDecimal remainingPenOnly = penAmount.subtract(paidPen.min(penAmount)).max(BigDecimal.ZERO);
                BigDecimal penaltyPaidRemaining = paidPen.subtract(paidPen.min(penAmount));
                BigDecimal remainingIntOfInt = intOfIntAmount.subtract(penaltyPaidRemaining).max(BigDecimal.ZERO);

                interestDue = interestDue.add(remainingInterest);
                principalDue = principalDue.add(remainingPrincipal);
                penaltyDue = penaltyDue.add(remainingPenOnly);
                interestOfInterestDue = interestOfInterestDue.add(remainingIntOfInt);
            }
        }

        BigDecimal totalDue = principalDue.add(interestDue).add(penaltyDue).add(interestOfInterestDue).setScale(2, RoundingMode.HALF_UP);

        return Map.of(
                "loanId", loanId,
                "totalDue", totalDue,
                "principalDue", principalDue.setScale(2, RoundingMode.HALF_UP),
                "interestDue", interestDue.setScale(2, RoundingMode.HALF_UP),
                "penaltyDue", penaltyDue.setScale(2, RoundingMode.HALF_UP),
                "interestOfInterestDue", interestOfInterestDue.setScale(2, RoundingMode.HALF_UP),
                "overdueCount", overdueCount
        );
    }

    @Transactional
    public LoanSchedule updateSchedulePenalty(UUID scheduleId, BigDecimal penaltyAmount, BigDecimal interestOfInterestAmount) {
        LoanSchedule schedule = loanScheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan schedule not found"));

        if (penaltyAmount != null) {
            schedule.setPenaltyAmount(penaltyAmount.max(BigDecimal.ZERO));
        }
        if (interestOfInterestAmount != null) {
            schedule.setInterestOfInterestAmount(interestOfInterestAmount.max(BigDecimal.ZERO));
        }
        return loanScheduleRepository.save(schedule);
    }

    // ─── Repayment ────────────────────────────────────────────────────────────

    @Transactional
    public Loan processRepayment(UUID loanId, BigDecimal paymentAmount, UUID cashAccountId, String referenceNo) {
        Loan loan = loanRepository.findById(loanId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Loan not found"));

        if (!"ACTIVE".equals(loan.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Loan is not active");
        }

        LoanType loanType = loanTypeRepository.findById(loan.getLoanTypeId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Loan type not found"));

        long now = System.currentTimeMillis();

        // Freshly recalculate penalties as of payment time
        List<LoanSchedule> schedules = recalculateLoanPenalty(loanId, now);

        BigDecimal remaining = paymentAmount;
        BigDecimal totalPrincipalPaid = BigDecimal.ZERO;
        BigDecimal totalInterestPaid = BigDecimal.ZERO;
        BigDecimal totalPenaltyPaid = BigDecimal.ZERO;

        for (LoanSchedule schedule : schedules) {
            if ("PAID".equals(schedule.getStatus()))
                continue;
            if (remaining.compareTo(BigDecimal.ZERO) <= 0)
                break;

            // 1. Pay Penalty & Late Charges First
            BigDecimal penAmount = schedule.getPenaltyAmount() != null ? schedule.getPenaltyAmount() : BigDecimal.ZERO;
            BigDecimal intOfIntAmount = schedule.getInterestOfInterestAmount() != null ? schedule.getInterestOfInterestAmount() : BigDecimal.ZERO;
            BigDecimal totalPenaltyDue = penAmount.add(intOfIntAmount);
            BigDecimal paidPen = schedule.getPaidPenaltyAmount() != null ? schedule.getPaidPenaltyAmount() : BigDecimal.ZERO;
            BigDecimal penaltyRemaining = totalPenaltyDue.subtract(paidPen).max(BigDecimal.ZERO);

            BigDecimal penaltyPayment = remaining.min(penaltyRemaining);
            remaining = remaining.subtract(penaltyPayment);
            totalPenaltyPaid = totalPenaltyPaid.add(penaltyPayment);
            schedule.setPaidPenaltyAmount(paidPen.add(penaltyPayment));

            // 2. Pay Interest Second
            BigDecimal paid = schedule.getPaidAmount() != null ? schedule.getPaidAmount() : BigDecimal.ZERO;
            BigDecimal interestPaidSoFar = paid.min(schedule.getInterestAmount());
            BigDecimal interestRemaining = schedule.getInterestAmount().subtract(interestPaidSoFar).max(BigDecimal.ZERO);

            BigDecimal interestPayment = remaining.min(interestRemaining);
            remaining = remaining.subtract(interestPayment);
            totalInterestPaid = totalInterestPaid.add(interestPayment);

            // 3. Pay Principal Third
            BigDecimal principalPaidSoFar = paid.subtract(interestPaidSoFar).max(BigDecimal.ZERO);
            BigDecimal principalRemaining = schedule.getPrincipalAmount().subtract(principalPaidSoFar).max(BigDecimal.ZERO);

            BigDecimal principalPayment = remaining.min(principalRemaining);
            remaining = remaining.subtract(principalPayment);
            totalPrincipalPaid = totalPrincipalPaid.add(principalPayment);

            // Update schedule paid amount (principal + interest)
            schedule.setPaidAmount(paid.add(interestPayment).add(principalPayment));

            // Check if schedule is fully settled
            BigDecimal newPrincipalRemaining = principalRemaining.subtract(principalPayment);
            BigDecimal newInterestRemaining = interestRemaining.subtract(interestPayment);
            BigDecimal newPenaltyRemaining = penaltyRemaining.subtract(penaltyPayment);

            if (newPrincipalRemaining.compareTo(BigDecimal.ZERO) <= 0
                    && newInterestRemaining.compareTo(BigDecimal.ZERO) <= 0
                    && newPenaltyRemaining.compareTo(BigDecimal.ZERO) <= 0) {
                schedule.setStatus("PAID");
            } else {
                schedule.setStatus("PARTIAL");
            }
            loanScheduleRepository.save(schedule);
        }

        // Record loan transaction
        BigDecimal actualPaid = paymentAmount.subtract(remaining);
        LoanTransaction txn = new LoanTransaction();
        txn.setLoanId(loanId);
        txn.setTransactionType("REPAYMENT");
        txn.setAmount(actualPaid);
        txn.setPrincipalPortion(totalPrincipalPaid);
        txn.setInterestPortion(totalInterestPaid);
        txn.setPenaltyPortion(totalPenaltyPaid);
        txn.setReferenceNo(referenceNo);
        txn.setCreatedAt(now);
        loanTransactionRepository.save(txn);

        String ftp = referenceNo != null ? referenceNo : "REPAY-" + loanId;

        // Journal entries
        UUID principalAccountId = "LongTerm".equals(loanType.getLoanTerm())
                ? loanType.getLongTermPrincipalAccount()
                : loanType.getShortTermPrincipalAccount();
        UUID interestAccountId = null;
        String intSetting = readSetting("loan_interest_account_id");
        if (intSetting != null && !intSetting.isBlank()) {
            try { interestAccountId = UUID.fromString(intSetting); } catch (Exception ignored) {}
        }
        if (interestAccountId == null) {
            interestAccountId = loanType.getInterestCollectiveAccount();
        }

        UUID penaltyAccountId = loanType.getPenaltyCollectiveAccount();
        if (penaltyAccountId == null) {
            String penSetting = readSetting("loan_penalty_account_id");
            if (penSetting != null && !penSetting.isBlank()) {
                try { penaltyAccountId = UUID.fromString(penSetting); } catch (Exception ignored) {}
            }
        }

        // Debit: cash/bank (cash received)
        journalEntryService.recordDebitEntry(
                cashAccountId, loanId, ftp, now, "Loan repayment", actualPaid.doubleValue());

        // Credit: principal account
        if (totalPrincipalPaid.compareTo(BigDecimal.ZERO) > 0 && principalAccountId != null) {
            journalEntryService.recordCreditEntry(
                    principalAccountId, loanId, ftp, now, "Loan principal repayment", totalPrincipalPaid.doubleValue());
        }

        // Credit: interest income account
        if (totalInterestPaid.compareTo(BigDecimal.ZERO) > 0 && interestAccountId != null) {
            journalEntryService.recordCreditEntry(
                    interestAccountId, loanId, ftp, now, "Loan interest income", totalInterestPaid.doubleValue());
        }

        // Credit: penalty income account
        if (totalPenaltyPaid.compareTo(BigDecimal.ZERO) > 0 && penaltyAccountId != null) {
            journalEntryService.recordCreditEntry(
                    penaltyAccountId, loanId, ftp, now, "Loan penalty income", totalPenaltyPaid.doubleValue());
        }

        // Check if loan is fully paid → close it
        boolean allPaid = loanScheduleRepository
                .findByLoanIdAndStatusNot(loanId, "PAID").isEmpty();
        if (allPaid) {
            loan.setStatus("CLOSED");
            loanRepository.save(loan);
        }

        return loanRepository.findById(loanId).orElse(loan);
    }

    // ─── Queries ──────────────────────────────────────────────────────────────

    public List<Loan> getAllLoans() {
        return loanRepository.findAll();
    }

    public Page<Loan> getLoansPaged(Pageable pageable) {
        return loanRepository.findAll(pageable);
    }

    public List<LoanSchedule> getScheduleForLoan(UUID loanId) {
        return loanScheduleRepository.findByLoanIdOrderByInstallmentNo(loanId);
    }

    public List<LoanTransaction> getTransactionsForLoan(UUID loanId) {
        return loanTransactionRepository.findByLoanId(loanId);
    }
}
