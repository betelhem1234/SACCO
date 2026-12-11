package com.example.ngrxcrud.api.service;

import com.example.ngrxcrud.api.dto.MemberExitRequestDto;
import com.example.ngrxcrud.api.model.*;
import com.example.ngrxcrud.api.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class MemberExitService {
    private final MemberExitRequestRepository memberExitRequestRepository;
    private final MemberRepository memberRepository;
    private final SettingRepository settingRepository;
    private final LoanRepository loanRepository;
    private final LoanTransactionRepository loanTransactionRepository;
    private final SavingRepository savingRepository;
    private final WithdrawalRepository withdrawalRepository;
    private final SharePurchaseRepository sharePurchaseRepository;
    private final ShareHistoryRepository shareHistoryRepository;
    private final JournalEntryService journalEntryService;
    private final SavingTypeRepository savingTypeRepository;

    
    private BigDecimal getTotalSavings(UUID memberId) {
        List<Saving> allSavings = savingRepository.findByMemberId(memberId);
        List<Withdrawal> allWithdrawals = withdrawalRepository.findByMemberId(memberId);
        
        double deposits = allSavings.stream()
            .filter(s -> SavingStatus.resolve(s.getStatus()).postsToLedger())
            .mapToDouble(Saving::getSavingAmount)
            .sum();
            
        double withdrawals = allWithdrawals.stream()
            .filter(w -> WithdrawalStatus.resolve(w.getStatus()).postsToLedger())
            .mapToDouble(Withdrawal::getAmount)
            .sum();
            
        return BigDecimal.valueOf(deposits - withdrawals);
    }


    private BigDecimal getTotalShares(UUID memberId) {
        return sharePurchaseRepository.findByMemberId(memberId).stream()
                .map(sp -> BigDecimal.valueOf(sp.getTotalAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private BigDecimal getOutstandingLoans(UUID memberId) {
        List<Loan> memberLoans = loanRepository.findByMemberId(memberId);
        BigDecimal totalBal = BigDecimal.ZERO;
        
        for (Loan l : memberLoans) {
            if (!"ACTIVE".equals(l.getStatus()) && !"ARREARS".equals(l.getStatus())) continue;
            List<LoanTransaction> txs = loanTransactionRepository.findByLoanId(l.getId());
            BigDecimal bal = BigDecimal.ZERO;
            for (LoanTransaction tx : txs) {
                if ("DISBURSEMENT".equals(tx.getTransactionType())) {
                    bal = bal.add(tx.getAmount());
                } else if ("REPAYMENT".equals(tx.getTransactionType())) {
                    bal = bal.subtract(tx.getPrincipalPortion());
                }
            }
            totalBal = totalBal.add(bal);
        }
        return totalBal;
    }

    public MemberExitRequestDto calculateExit(UUID memberId) {
        BigDecimal outstandingLoans = getOutstandingLoans(memberId);
        if (outstandingLoans.compareTo(BigDecimal.ZERO) > 0) {
            throw new RuntimeException("Member has outstanding loans of " + outstandingLoans + ". Please clear loans before requesting exit.");
        }

        BigDecimal savings = getTotalSavings(memberId);
        BigDecimal shares = getTotalShares(memberId);

        BigDecimal fee = BigDecimal.ZERO;
        Optional<Setting> feeEnabledOpt = settingRepository.findByKey("TERMINATION_FEE_ENABLED");
        boolean feeEnabled = feeEnabledOpt.map(setting -> "true".equalsIgnoreCase(setting.getValue())).orElse(false);

        if (feeEnabled) {
            Optional<Setting> feeTypeOpt = settingRepository.findByKey("TERMINATION_FEE_TYPE");
            String feeType = feeTypeOpt.map(Setting::getValue).orElse("FLAT");
            
            Optional<Setting> feeValOpt = settingRepository.findByKey("TERMINATION_FEE_VALUE");
            BigDecimal feeValue = feeValOpt.map(setting -> new BigDecimal(setting.getValue())).orElse(BigDecimal.ZERO);

            if ("PERCENTAGE".equalsIgnoreCase(feeType)) {
                // Calculate percentage based on savings
                fee = savings.multiply(feeValue).divide(BigDecimal.valueOf(100));
            } else {
                fee = feeValue;
            }
        }

        MemberExitRequestDto dto = new MemberExitRequestDto();
        dto.setMemberId(memberId);
        dto.setSavingsAmount(savings);
        dto.setSharesAmount(shares);
        dto.setTerminationFee(fee);
        
        Member m = memberRepository.findById(memberId).orElse(null);
        if (m != null) dto.setMemberName(m.getFullName());
        
        return dto;
    }

    @Transactional
    public MemberExitRequest requestExit(MemberExitRequestDto dto) {
        MemberExitRequestDto calculated = calculateExit(dto.getMemberId()); // re-verify

        MemberExitRequest req = new MemberExitRequest();
        req.setMemberId(dto.getMemberId());
        req.setRequestDate(Instant.now().toEpochMilli());
        req.setStatus("PENDING");
        req.setSavingsAmount(calculated.getSavingsAmount());
        req.setSharesAmount(calculated.getSharesAmount());
        req.setTerminationFee(calculated.getTerminationFee());
        req.setReason(dto.getReason());

        return memberExitRequestRepository.save(req);
    }

    public List<MemberExitRequestDto> getAllRequests() {
        return memberExitRequestRepository.findAll().stream().map(this::mapToDto).collect(Collectors.toList());
    }

    @Transactional
    public MemberExitRequest approveExit(UUID requestId, UUID approvedBy) {
        MemberExitRequest req = memberExitRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));
        
        if (!"PENDING".equals(req.getStatus())) {
            throw new RuntimeException("Request is not PENDING");
        }

        req.setStatus("APPROVED");
        req.setApprovedBy(approvedBy);
        req.setApprovedAt(Instant.now().toEpochMilli());

        // Update member status to 2 (Exited)
        memberRepository.findById(req.getMemberId()).ifPresent(m -> {
            m.setStatus(2);
            memberRepository.save(m);
        });

        return memberExitRequestRepository.save(req);
    }

    @Transactional
    public MemberExitRequest payoutSavings(UUID requestId, String feeSource, String payoutMethod, UUID payoutBy, UUID feeBankAccountId, String feeTransactionReference, UUID deductFromSavingTypeId, UUID payoutAccountId, UUID payoutTransferMemberId, UUID payoutTransferSavingTypeId) {
        MemberExitRequest req = memberExitRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));
        
        if (!"APPROVED".equals(req.getStatus())) {
            throw new RuntimeException("Request is not APPROVED");
        }
        if (req.isSavingsPaid()) {
            throw new RuntimeException("Savings have already been paid out.");
        }

        req.setSavingsPaid(true);
        req.setFeeSource(feeSource);
        req.setPayoutMethod(payoutMethod);
        req.setPayoutBy(payoutBy);
        req.setPayoutDate(Instant.now().toEpochMilli());
        req.setFeeBankAccountId(feeBankAccountId);
        req.setFeeTransactionReference(feeTransactionReference);
        req.setDeductFromSavingTypeId(deductFromSavingTypeId);
        req.setPayoutAccountId(payoutAccountId);
        req.setPayoutTransferMemberId(payoutTransferMemberId);
        req.setPayoutTransferSavingTypeId(payoutTransferSavingTypeId);

        if (req.isSavingsPaid() && req.isSharesPaid()) {
            req.setStatus("COMPLETED");
        }

        Long now = req.getPayoutDate();
        String ftp = "EXITSAV-" + req.getId().toString().substring(0, 8).toUpperCase();
        
        UUID feeIncomeAccountId = settingRepository.findByKey("TERMINATION_FEE_INCOME_ACCOUNT")
                .map(s -> UUID.fromString(s.getValue())).orElse(null);

        if (req.getTerminationFee().compareTo(BigDecimal.ZERO) > 0 && feeIncomeAccountId == null) {
            throw new RuntimeException("Termination fee income account not configured in settings");
        }

        // 2. Post Fee Entries
        BigDecimal fee = req.getTerminationFee();
        if (fee.compareTo(BigDecimal.ZERO) > 0) {
            if ("BANK".equals(feeSource)) {
                journalEntryService.recordDebitEntry(feeBankAccountId, req.getId(), ftp, now, "Termination Fee Collected", fee.doubleValue());
                journalEntryService.recordCreditEntry(feeIncomeAccountId, req.getId(), ftp, now, "Termination Fee Income", fee.doubleValue());
            } else if ("SAVING".equals(feeSource)) {
                UUID savingLiabilityAcc = savingTypeRepository.findById(deductFromSavingTypeId).map(com.example.ngrxcrud.api.model.SavingType::getAccountId).orElseThrow(() -> new RuntimeException("Saving type account not found"));
                journalEntryService.recordDebitEntry(savingLiabilityAcc, req.getId(), ftp, now, "Termination Fee Deducted from Savings", fee.doubleValue());
                journalEntryService.recordCreditEntry(feeIncomeAccountId, req.getId(), ftp, now, "Termination Fee Income", fee.doubleValue());
            }
        }

                        // 3. Post Savings Payout Entries
        java.util.Map<UUID, BigDecimal> savingsPerType = new java.util.HashMap<>();
        
        // Sum all deposits per type
        for (com.example.ngrxcrud.api.model.Saving s : savingRepository.findByMemberId(req.getMemberId())) {
            if (com.example.ngrxcrud.api.model.SavingStatus.resolve(s.getStatus()).postsToLedger()) {
                savingsPerType.merge(s.getSavingType(), BigDecimal.valueOf(s.getSavingAmount()), BigDecimal::add);
            }
        }
        
        // Subtract all withdrawals per type
        for (com.example.ngrxcrud.api.model.Withdrawal w : withdrawalRepository.findByMemberId(req.getMemberId())) {
            if (com.example.ngrxcrud.api.model.WithdrawalStatus.resolve(w.getStatus()).postsToLedger()) {
                savingsPerType.merge(w.getSavingType(), BigDecimal.valueOf(-w.getAmount()), BigDecimal::add);
            }
        }
        
        for (java.util.Map.Entry<UUID, BigDecimal> entry : savingsPerType.entrySet()) {
            BigDecimal amt = entry.getValue();
            if (amt.compareTo(BigDecimal.ZERO) > 0) {
                UUID liabAcc = savingTypeRepository.findById(entry.getKey()).map(com.example.ngrxcrud.api.model.SavingType::getAccountId).orElse(null);
                if (liabAcc != null) {
                    BigDecimal debitAmt = amt;
                    if ("SAVING".equals(feeSource) && entry.getKey().equals(deductFromSavingTypeId)) {
                        debitAmt = amt.subtract(fee);
                    }
                    if (debitAmt.compareTo(BigDecimal.ZERO) > 0) {
                        journalEntryService.recordDebitEntry(liabAcc, req.getId(), ftp, now, "Savings Payout on Exit", debitAmt.doubleValue());
                    }
                }

                // Record -ve saving row for the exiting member
                com.example.ngrxcrud.api.model.Saving exitSaving = new com.example.ngrxcrud.api.model.Saving();
                exitSaving.setMemberId(req.getMemberId());
                exitSaving.setSavingType(entry.getKey());
                exitSaving.setSavingAmount(-amt.doubleValue());
                exitSaving.setStatus(com.example.ngrxcrud.api.model.SavingStatus.POSTED);
                exitSaving.setSavingDate(now);
                exitSaving.setApprovedAt(now);
                exitSaving.setCreatedAt(now);
                exitSaving.setAccountId(liabAcc != null ? liabAcc : req.getMemberId());
                exitSaving.setFtp(ftp);
                exitSaving.setApprovedBy(payoutBy);
                exitSaving.setRemark("Savings Payout on Exit");
                savingRepository.save(exitSaving);
            }
        }

        BigDecimal netPayout = req.getSavingsAmount();
        if ("SAVING".equals(feeSource)) {
            netPayout = netPayout.subtract(fee);
        }
        
        if (netPayout.compareTo(BigDecimal.ZERO) > 0) {
            if ("TRANSFER".equals(payoutMethod)) {
                UUID targetLiabAcc = savingTypeRepository.findById(payoutTransferSavingTypeId).map(com.example.ngrxcrud.api.model.SavingType::getAccountId).orElseThrow(() -> new RuntimeException("Target saving type account not found"));
                journalEntryService.recordCreditEntry(targetLiabAcc, req.getId(), ftp, now, "Internal Transfer from Member Exit Savings", netPayout.doubleValue());
                
                com.example.ngrxcrud.api.model.Saving targetSaving = new com.example.ngrxcrud.api.model.Saving();
                targetSaving.setMemberId(payoutTransferMemberId);
                targetSaving.setSavingType(payoutTransferSavingTypeId);
                targetSaving.setSavingAmount(netPayout.doubleValue());
                targetSaving.setStatus(com.example.ngrxcrud.api.model.SavingStatus.POSTED);
                targetSaving.setSavingDate(now);
                targetSaving.setApprovedAt(now);
                targetSaving.setCreatedAt(now);
                targetSaving.setAccountId(targetLiabAcc);
                targetSaving.setFtp(ftp);
                targetSaving.setApprovedBy(payoutBy);
                targetSaving.setRemark("Received from Member Exit Transfer");
                savingRepository.save(targetSaving);
            } else {
                journalEntryService.recordCreditEntry(payoutAccountId, req.getId(), ftp, now, "Net Savings Payout", netPayout.doubleValue());
            }
        }

        return memberExitRequestRepository.save(req);
    }

    @Transactional
    public MemberExitRequest payoutShares(UUID requestId, String payoutMethod, UUID payoutBy, UUID payoutAccountId, UUID payoutTransferMemberId, UUID payoutTransferSavingTypeId) {
        MemberExitRequest req = memberExitRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));
        
        if (!"APPROVED".equals(req.getStatus())) {
            throw new RuntimeException("Request is not APPROVED");
        }
        if (req.isSharesPaid()) {
            throw new RuntimeException("Shares have already been paid out.");
        }

        req.setSharesPaid(true);
        req.setSharesPayoutMethod(payoutMethod);
        req.setSharesPayoutBy(payoutBy);
        req.setSharesPayoutDate(Instant.now().toEpochMilli());
        req.setSharesPayoutAccountId(payoutAccountId);
        req.setSharesPayoutTransferMemberId(payoutTransferMemberId);
        req.setSharesPayoutTransferSavingTypeId(payoutTransferSavingTypeId);

        if (req.isSavingsPaid() && req.isSharesPaid()) {
            req.setStatus("COMPLETED");
        }

        Long now = req.getSharesPayoutDate();
        String ftp = "EXITSHR-" + req.getId().toString().substring(0, 8).toUpperCase();
        
        UUID shareLiabilityAccountId = settingRepository.findByKey("share_purchase_account_id")
                .map(s -> UUID.fromString(s.getValue())).orElse(null);
        if (shareLiabilityAccountId == null) throw new RuntimeException("Share purchase liability account not configured in settings");

        BigDecimal shares = req.getSharesAmount();
        if (shares.compareTo(BigDecimal.ZERO) > 0) {
            journalEntryService.recordDebitEntry(shareLiabilityAccountId, req.getId(), ftp, now, "Shares Payout on Exit", shares.doubleValue());
            
            // 1. Calculate total units for member
            double totalUnits = sharePurchaseRepository.findByMemberId(req.getMemberId()).stream()
                    .filter(sp -> com.example.ngrxcrud.api.model.ShareStatus.resolve(sp.getStatus()).postsToLedger())
                    .mapToDouble(sp -> sp.getUnits() != null ? sp.getUnits() : 0.0)
                    .sum();

            // 2. Close active share_history rows
            shareHistoryRepository.closeAllForMember(req.getMemberId(), now);

            // 3. Record -ve share purchase row
            com.example.ngrxcrud.api.model.SharePurchase exitPurchase = new com.example.ngrxcrud.api.model.SharePurchase();
            exitPurchase.setMemberId(req.getMemberId());
            exitPurchase.setUnits(-totalUnits);
            exitPurchase.setTotalAmount(-shares.doubleValue());
            exitPurchase.setPurchaseDate(now);
            exitPurchase.setCreatedAt(now);
            exitPurchase.setApprovedAt(now);
            exitPurchase.setApprovedBy(payoutBy);
            exitPurchase.setStatus(com.example.ngrxcrud.api.model.ShareStatus.POSTED);
            exitPurchase.setFtp(ftp);
            exitPurchase.setRemark("Shares Redeemed on Exit");
            sharePurchaseRepository.save(exitPurchase);

            if ("TRANSFER".equals(payoutMethod)) {
                UUID targetLiabAcc = savingTypeRepository.findById(payoutTransferSavingTypeId).map(com.example.ngrxcrud.api.model.SavingType::getAccountId).orElseThrow(() -> new RuntimeException("Target saving type account not found"));
                journalEntryService.recordCreditEntry(targetLiabAcc, req.getId(), ftp, now, "Internal Transfer from Member Exit Shares", shares.doubleValue());
                
                com.example.ngrxcrud.api.model.Saving targetSaving = new com.example.ngrxcrud.api.model.Saving();
                targetSaving.setMemberId(payoutTransferMemberId);
                targetSaving.setSavingType(payoutTransferSavingTypeId);
                targetSaving.setSavingAmount(shares.doubleValue());
                targetSaving.setStatus(com.example.ngrxcrud.api.model.SavingStatus.POSTED);
                targetSaving.setSavingDate(now);
                targetSaving.setApprovedAt(now);
                targetSaving.setCreatedAt(now);
                targetSaving.setAccountId(targetLiabAcc);
                targetSaving.setFtp(ftp);
                targetSaving.setApprovedBy(payoutBy);
                targetSaving.setRemark("Received from Member Exit Share Transfer");
                savingRepository.save(targetSaving);
            } else {
                journalEntryService.recordCreditEntry(payoutAccountId, req.getId(), ftp, now, "Shares Exit Payout", shares.doubleValue());
            }
        }

        return memberExitRequestRepository.save(req);
    }

    private MemberExitRequestDto mapToDto(MemberExitRequest entity) {
        MemberExitRequestDto dto = new MemberExitRequestDto();
        dto.setId(entity.getId());
        dto.setMemberId(entity.getMemberId());
        dto.setRequestDate(entity.getRequestDate());
        dto.setStatus(entity.getStatus());
        dto.setSavingsAmount(entity.getSavingsAmount());
        dto.setSharesAmount(entity.getSharesAmount());
        dto.setTerminationFee(entity.getTerminationFee());
        dto.setFeeSource(entity.getFeeSource());
        dto.setPayoutMethod(entity.getPayoutMethod());
        dto.setReason(entity.getReason());
        
        memberRepository.findById(entity.getMemberId()).ifPresent(m -> dto.setMemberName(m.getFullName()));
        return dto;
    }
    @Transactional
    public MemberExitRequest reverseExitStage(UUID requestId, UUID reversedBy) {
        MemberExitRequest req = memberExitRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));
        
        if ("PENDING".equals(req.getStatus())) {
            throw new RuntimeException("Request is already PENDING.");
        }
        
        // 1. If Shares are paid, reverse the shares payout
        if (req.isSharesPaid()) {
            String ftp = "EXITSHR-" + req.getId().toString().substring(0, 8).toUpperCase();
            journalEntryService.deleteEntriesByFtp(ftp);
            savingRepository.deleteByFtp(ftp);
            sharePurchaseRepository.deleteByFtp(ftp);
            if (req.getSharesPayoutDate() != null) {
                shareHistoryRepository.reopenAllForMember(req.getMemberId(), req.getSharesPayoutDate());
            }
            
            req.setSharesPaid(false);
            req.setSharesPayoutMethod(null);
            req.setSharesPayoutBy(null);
            req.setSharesPayoutDate(null);
            req.setSharesPayoutAccountId(null);
            req.setSharesPayoutTransferMemberId(null);
            req.setSharesPayoutTransferSavingTypeId(null);
            
            req.setStatus("APPROVED");
            return memberExitRequestRepository.save(req);
        }
        
        // 2. If Savings are paid, reverse the savings payout
        if (req.isSavingsPaid()) {
            String ftp = "EXITSAV-" + req.getId().toString().substring(0, 8).toUpperCase();
            journalEntryService.deleteEntriesByFtp(ftp);
            savingRepository.deleteByFtp(ftp);
            
            req.setSavingsPaid(false);
            req.setFeeSource(null);
            req.setPayoutMethod(null);
            req.setPayoutBy(null);
            req.setPayoutDate(null);
            req.setFeeBankAccountId(null);
            req.setFeeTransactionReference(null);
            req.setDeductFromSavingTypeId(null);
            req.setPayoutAccountId(null);
            req.setPayoutTransferMemberId(null);
            req.setPayoutTransferSavingTypeId(null);
            
            req.setStatus("APPROVED");
            return memberExitRequestRepository.save(req);
        }
        
        // 3. If neither are paid but status is APPROVED, reverse to PENDING
        if ("APPROVED".equals(req.getStatus())) {
            req.setStatus("PENDING");
            req.setApprovedBy(null);
            req.setApprovedAt(null);
            
            // Revert member status to ACTIVE
            com.example.ngrxcrud.api.model.Member m = memberRepository.findById(req.getMemberId())
                    .orElseThrow(() -> new RuntimeException("Member not found"));
            m.setStatus(1);
            memberRepository.save(m);
            
            return memberExitRequestRepository.save(req);
        }
        
                // 4. If REJECTED, reverse to PENDING
        if ("REJECTED".equals(req.getStatus())) {
            req.setStatus("PENDING");
            req.setApprovedBy(null);
            req.setApprovedAt(null);
            return memberExitRequestRepository.save(req);
        }
        return req;
    }
    @Transactional
    public void deleteExitRequest(UUID requestId) {
        MemberExitRequest req = memberExitRequestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Request not found"));
        if (!"PENDING".equals(req.getStatus())) {
            throw new RuntimeException("Only PENDING requests can be deleted.");
        }
        memberExitRequestRepository.delete(req);
    }

}
