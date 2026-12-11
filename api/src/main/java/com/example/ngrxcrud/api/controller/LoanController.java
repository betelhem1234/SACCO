package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.dto.LoanApprovalRequest;
import com.example.ngrxcrud.api.model.*;
import com.example.ngrxcrud.api.service.LoanService;
import com.example.ngrxcrud.api.util.SecurityUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/loans")
@CrossOrigin(origins = "*")
public class LoanController {

    @Autowired
    private LoanService loanService;

    // ─── Loan Requests ────────────────────────────────────────────────────────

    @GetMapping("/requests")
    @PreAuthorize("hasAuthority('LOAN_READ')")
    public List<LoanRequest> getAllRequests() {
        return loanService.getAllRequests();
    }

    @GetMapping("/requests/paged")
    @PreAuthorize("hasAuthority('LOAN_READ')")
    public Page<LoanRequest> getRequestsPaged(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return loanService.getRequestsPaged(pageable);
    }

    @GetMapping("/requests/{id}")
    @PreAuthorize("hasAuthority('LOAN_READ')")
    public LoanRequest getRequestById(@PathVariable UUID id) {
        return loanService.getRequestById(id);
    }

    @PostMapping("/request")
    @PreAuthorize("hasAuthority('LOAN_CREATE')")
    public LoanRequest createRequest(@RequestBody LoanRequest req) {
        return loanService.createLoanRequest(req, SecurityUtil.currentUserId());
    }

    @PostMapping("/requests/{requestId}/verify-docs")
    @PreAuthorize("hasAuthority('LOAN_DOC_VERIFY') or hasRole('SUPER_ADMIN') or hasRole('MANAGER')")
    public LoanRequest verifyDocuments(@PathVariable UUID requestId, @RequestBody(required = false) Map<String, String> body) {
        String note = body != null ? body.get("note") : null;
        return loanService.verifyDocuments(requestId, SecurityUtil.currentUserId(), note);
    }

    @PostMapping("/requests/{requestId}/audit-review")
    @PreAuthorize("hasAuthority('LOAN_AUDIT_REVIEW') or hasRole('SUPER_ADMIN') or hasRole('MANAGER') or hasRole('AUDITOR')")
    public LoanRequest auditReview(@PathVariable UUID requestId, @RequestBody(required = false) Map<String, String> body) {
        String note = body != null ? body.get("note") : null;
        return loanService.auditReview(requestId, SecurityUtil.currentUserId(), note);
    }

    /**
     * Approve a loan request; creates Loan + schedule.
     * Body (optional): LoanApprovalRequest
     */
    @PostMapping("/approve/{requestId}")
    @PreAuthorize("hasAuthority('LOAN_APPROVE') or hasRole('SUPER_ADMIN') or hasRole('MANAGER')")
    public Loan approve(@PathVariable UUID requestId, @RequestBody(required = false) LoanApprovalRequest body) {
        return loanService.approveLoanRequest(requestId, SecurityUtil.currentUserId(), body);
    }

    @PostMapping("/reject/{requestId}")
    @PreAuthorize("hasAuthority('LOAN_REJECT') or hasRole('SUPER_ADMIN') or hasRole('MANAGER')")
    public LoanRequest reject(@PathVariable UUID requestId) {
        return loanService.rejectLoanRequest(requestId, SecurityUtil.currentUserId());
    }

    @PostMapping("/requests/{requestId}/reverse")
    @PreAuthorize("hasAuthority('LOAN_APPROVE') or hasAuthority('LOAN_AUDIT_REVIEW') or hasAuthority('LOAN_DOC_VERIFY') or hasRole('SUPER_ADMIN') or hasRole('MANAGER')")
    public LoanRequest reverseRequestStage(@PathVariable UUID requestId, @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return loanService.reverseLoanRequestStage(requestId, SecurityUtil.currentUserId(), reason);
    }

    @PostMapping("/requests/{requestId}/reverse-approval")
    @PreAuthorize("hasAuthority('LOAN_APPROVE') or hasRole('SUPER_ADMIN') or hasRole('MANAGER')")
    public LoanRequest reverseApproval(@PathVariable UUID requestId, @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return loanService.reverseApproval(requestId, SecurityUtil.currentUserId(), reason);
    }

    @PostMapping("/requests/{requestId}/reverse-audit")
    @PreAuthorize("hasAuthority('LOAN_AUDIT_REVIEW') or hasRole('SUPER_ADMIN') or hasRole('MANAGER') or hasRole('AUDITOR')")
    public LoanRequest reverseAudit(@PathVariable UUID requestId, @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return loanService.reverseAudit(requestId, SecurityUtil.currentUserId(), reason);
    }

    @PostMapping("/requests/{requestId}/reverse-verification")
    @PreAuthorize("hasAuthority('LOAN_DOC_VERIFY') or hasRole('SUPER_ADMIN') or hasRole('MANAGER')")
    public LoanRequest reverseVerification(@PathVariable UUID requestId, @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return loanService.reverseDocVerification(requestId, SecurityUtil.currentUserId(), reason);
    }

    @PostMapping("/requests/{requestId}/reverse-rejection")
    @PreAuthorize("hasAuthority('LOAN_REJECT') or hasRole('SUPER_ADMIN') or hasRole('MANAGER')")
    public LoanRequest reverseRejection(@PathVariable UUID requestId, @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return loanService.reverseRejection(requestId, SecurityUtil.currentUserId(), reason);
    }

    // ─── Loans ────────────────────────────────────────────────────────────────

    @GetMapping
    @PreAuthorize("hasAuthority('LOAN_READ')")
    public List<Loan> getAllLoans() {
        return loanService.getAllLoans();
    }

    @GetMapping("/paged")
    @PreAuthorize("hasAuthority('LOAN_READ')")
    public Page<Loan> getLoansPaged(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return loanService.getLoansPaged(pageable);
    }

    /**
     * Disburse a loan.
     * Body: { "cashAccountId": "<uuid>", "referenceNo": "REF-001", "feeSource": "FROM_DISBURSED_AMOUNT"|"FROM_BANK"|"FROM_SAVING", "feeAccountId": "<uuid>" }
     */
    @PostMapping("/disburse/{loanId}")
    @PreAuthorize("hasAuthority('LOAN_DISBURSE')")
    public Loan disburse(@PathVariable UUID loanId, @RequestBody Map<String, String> body) {
        UUID cashAccountId = UUID.fromString(body.get("cashAccountId"));
        String referenceNo = body.getOrDefault("referenceNo", null);
        String feeSource = body.get("feeSource");
        UUID feeAccountId = null;
        if (body.get("feeAccountId") != null && !body.get("feeAccountId").isBlank()) {
            try { feeAccountId = UUID.fromString(body.get("feeAccountId")); } catch (Exception ignored) {}
        }
        return loanService.disburseLoan(loanId, cashAccountId, referenceNo, feeSource, feeAccountId);
    }

    @PostMapping("/disburse/{loanId}/reverse")
    @PreAuthorize("hasAuthority('LOAN_DISBURSE') or hasRole('SUPER_ADMIN') or hasRole('MANAGER')")
    public Loan reverseDisbursement(@PathVariable UUID loanId, @RequestBody(required = false) Map<String, String> body) {
        String reason = body != null ? body.get("reason") : null;
        return loanService.reverseDisbursement(loanId, SecurityUtil.currentUserId(), reason);
    }

    // ─── Schedule ─────────────────────────────────────────────────────────────

    @GetMapping("/{loanId}/schedule")
    @PreAuthorize("hasAuthority('LOAN_READ')")
    public List<LoanSchedule> getSchedule(@PathVariable UUID loanId) {
        return loanService.getScheduleForLoan(loanId);
    }

    @GetMapping("/{loanId}/due")
    @PreAuthorize("hasAuthority('LOAN_READ')")
    public Map<String, Object> getDue(@PathVariable UUID loanId) {
        return loanService.getDueBreakdown(loanId);
    }

    @PostMapping("/{loanId}/recalculate-penalty")
    @PreAuthorize("hasAuthority('LOAN_UPDATE') or hasRole('SUPER_ADMIN') or hasRole('MANAGER')")
    public List<LoanSchedule> recalculatePenalty(
            @PathVariable UUID loanId,
            @RequestBody(required = false) Map<String, Object> body) {
        Long refDate = null;
        if (body != null && body.get("referenceDate") != null) {
            try {
                refDate = Long.valueOf(body.get("referenceDate").toString());
            } catch (Exception ignored) {}
        }
        return loanService.recalculateLoanPenalty(loanId, refDate);
    }

    @PutMapping("/schedules/{scheduleId}/penalty")
    @PreAuthorize("hasAuthority('LOAN_UPDATE') or hasRole('SUPER_ADMIN') or hasRole('MANAGER')")
    public LoanSchedule updateSchedulePenalty(
            @PathVariable UUID scheduleId,
            @RequestBody Map<String, Object> body) {
        BigDecimal penalty = null;
        BigDecimal intOfInt = null;
        if (body != null) {
            if (body.get("penaltyAmount") != null) {
                penalty = new BigDecimal(body.get("penaltyAmount").toString());
            }
            if (body.get("interestOfInterestAmount") != null) {
                intOfInt = new BigDecimal(body.get("interestOfInterestAmount").toString());
            }
        }
        return loanService.updateSchedulePenalty(scheduleId, penalty, intOfInt);
    }

    // ─── Repayment ────────────────────────────────────────────────────────────

    /**
     * Process a loan repayment.
     * Body: { "amount": 5000, "cashAccountId": "<uuid>", "referenceNo": "REC-001" }
     */
    @PostMapping("/repay/{loanId}")
    @PreAuthorize("hasAuthority('LOAN_UPDATE')")
    public Loan repay(@PathVariable UUID loanId, @RequestBody Map<String, String> body) {
        BigDecimal amount = new BigDecimal(body.get("amount"));
        UUID cashAccountId = UUID.fromString(body.get("cashAccountId"));
        String referenceNo = body.getOrDefault("referenceNo", null);
        return loanService.processRepayment(loanId, amount, cashAccountId, referenceNo);
    }

    // ─── Transactions ─────────────────────────────────────────────────────────

    @GetMapping("/{loanId}/transactions")
    @PreAuthorize("hasAuthority('LOAN_READ')")
    public List<LoanTransaction> getTransactions(@PathVariable UUID loanId) {
        return loanService.getTransactionsForLoan(loanId);
    }
}
