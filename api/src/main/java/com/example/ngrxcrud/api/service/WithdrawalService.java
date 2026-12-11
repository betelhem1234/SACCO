package com.example.ngrxcrud.api.service;

import com.example.ngrxcrud.api.model.Saving;
import com.example.ngrxcrud.api.model.SavingStatus;
import com.example.ngrxcrud.api.model.SavingType;
import com.example.ngrxcrud.api.model.Withdrawal;
import com.example.ngrxcrud.api.model.WithdrawalStatus;
import com.example.ngrxcrud.api.repository.SavingRepository;
import com.example.ngrxcrud.api.repository.SavingTypeRepository;
import com.example.ngrxcrud.api.repository.SettingRepository;
import com.example.ngrxcrud.api.repository.WithdrawalRepository;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.example.ngrxcrud.api.model.ApprovalTransactionType;
import java.math.BigDecimal;
import java.util.UUID;

@Service
public class WithdrawalService {

    public static final String WITHDRAWAL_REQUIRES_APPROVAL_KEY = "withdrawal_requires_approval";
    public static final String WITHDRAWAL_REQUIRES_DISBURSEMENT_KEY = "withdrawal_requires_disbursement";
    public static final String WITHDRAWAL_LIMIT_KEY = "withdrawal_limit";
    public static final String WITHDRAWAL_INTERVAL_DAYS_KEY = "withdrawal_interval_days";

    @Autowired
    private WithdrawalRepository withdrawalRepository;
    @Autowired
    private SavingTypeRepository savingTypeRepository;
    @Autowired
    private SavingRepository savingRepository;
    @Autowired
    private SettingRepository settingRepository;
    @Autowired
    private JournalEntryService journalEntryService;
    @Autowired
    private NotificationService notificationService;
    @Autowired(required = false)
    private ApprovalLimitService approvalLimitService;

    /**
     * Reads the global "requires approval" setting. When enabled, new withdrawals
     * enter the PENDING state and only post to the ledger once approved.
     */
    public boolean requiresApproval() {
        return settingRepository.findByKey(WITHDRAWAL_REQUIRES_APPROVAL_KEY)
                .map(s -> Boolean.parseBoolean(s.getValue()))
                .orElse(false);
    }

    /**
     * Reads the global "requires disbursement" setting. When enabled, approved
     * withdrawals enter the APPROVED state and only post to the ledger (affect
     * finance) once disbursed.
     */
    public boolean requiresDisbursement() {
        return settingRepository.findByKey(WITHDRAWAL_REQUIRES_DISBURSEMENT_KEY)
                .map(s -> Boolean.parseBoolean(s.getValue()))
                .orElse(false);
    }

    /**
     * Maximum amount allowed for a single withdrawal (0 = unlimited).
     */
    public double withdrawalLimit() {
        return settingRepository.findByKey(WITHDRAWAL_LIMIT_KEY)
                .map(s -> {
                    try {
                        return Double.parseDouble(s.getValue());
                    } catch (NumberFormatException e) {
                        return 0.0;
                    }
                })
                .orElse(0.0);
    }

    /**
     * Minimum number of days a member must wait between consecutive withdrawals
     * (0 = no interval restriction).
     */
    public int withdrawalIntervalDays() {
        return settingRepository.findByKey(WITHDRAWAL_INTERVAL_DAYS_KEY)
                .map(s -> {
                    try {
                        return (int) Math.round(Double.parseDouble(s.getValue()));
                    } catch (NumberFormatException e) {
                        return 0;
                    }
                })
                .orElse(0);
    }

    /**
     * Validates the per-withdrawal limit and the min-days interval between a
     * member's consecutive withdrawals. Zero/absent settings are ignored.
     */
    private void validateWithdrawal(Withdrawal withdrawal) {
        double limit = withdrawalLimit();
        if (limit > 0 && withdrawal.getAmount() != null && withdrawal.getAmount() > limit) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Withdrawal amount (" + withdrawal.getAmount() + ") exceeds the configured maximum limit (" + limit + ")");
        }

        int intervalDays = withdrawalIntervalDays();
        if (intervalDays > 0 && withdrawal.getMemberId() != null) {
            long minDate = (withdrawal.getDate() != null ? withdrawal.getDate() : System.currentTimeMillis())
                    - (long) intervalDays * 24L * 60L * 60L * 1000L;
            boolean hasRecent = withdrawalRepository.findByMemberId(withdrawal.getMemberId()).stream()
                    .filter(w -> !w.getId().equals(withdrawal.getId()))
                    .filter(w -> !WithdrawalStatus.REJECTED.equals(w.getStatus()))
                    .anyMatch(w -> w.getDate() != null && w.getDate() >= minDate);
            if (hasRecent) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "A withdrawal was already made within the required interval of " + intervalDays + " days");
            }
        }
    }

    private void validateBalance(Withdrawal withdrawal) {
        if (withdrawal.getMemberId() == null || withdrawal.getAmount() == null) return;
        UUID savingTypeId = withdrawal.getSavingType();
        double balance = savingRepository.findByMemberId(withdrawal.getMemberId()).stream()
                .filter(s -> savingTypeId == null || savingTypeId.equals(s.getSavingType()))
                .filter(s -> SavingStatus.resolve(s.getStatus()).postsToLedger())
                .mapToDouble(s -> s.getSavingAmount() != null ? s.getSavingAmount() : 0.0)
                .sum();
        if (balance < withdrawal.getAmount()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Insufficient savings balance (" + balance + ") for withdrawal of " + withdrawal.getAmount());
        }
    }

    @Transactional
    public Withdrawal createWithdrawal(Withdrawal withdrawal) {
        return createWithdrawal(withdrawal, null);
    }

    @Transactional
    public Withdrawal createWithdrawal(Withdrawal withdrawal, UUID requestedBy) {
        validateWithdrawal(withdrawal);
        validateBalance(withdrawal);
        withdrawal.setRequestedBy(requestedBy);
        if (withdrawal.getDate() == null) {
            withdrawal.setDate(System.currentTimeMillis());
        }
        if (withdrawal.getCreatedAt() == null) {
            withdrawal.setCreatedAt(System.currentTimeMillis());
        }
        if (requiresApproval()) {
            withdrawal.setStatus(WithdrawalStatus.PENDING);
        } else if (requiresDisbursement()) {
            withdrawal.setStatus(WithdrawalStatus.APPROVED);
        } else {
            withdrawal.setStatus(WithdrawalStatus.POSTED);
        }
        Withdrawal saved = withdrawalRepository.save(withdrawal);
        if (WithdrawalStatus.resolve(saved.getStatus()).postsToLedger()) {
            postToLedger(saved, saved.getDate());
        } else if (WithdrawalStatus.PENDING.equals(saved.getStatus())) {
            notificationService.notifyApprovers("WITHDRAWAL_APPROVE", "WITHDRAWAL_PENDING",
                    "Withdrawal pending approval",
                    "A withdrawal of " + saved.getAmount() + " was requested and needs your approval.",
                    "WITHDRAWAL", saved.getId());
        }
        return saved;
    }

    /**
     * Approves a PENDING withdrawal. When disbursement is enabled the withdrawal
     * moves to APPROVED (ledger impact happens at disbursement); otherwise it is
     * posted to the ledger immediately.
     */
    @Transactional
    public Withdrawal approveWithdrawal(UUID id, UUID approvedBy) {
        Withdrawal withdrawal = getWithdrawal(id);
        WithdrawalStatus status = WithdrawalStatus.resolve(withdrawal.getStatus());
        if (!status.canApprove()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Only PENDING withdrawals can be approved");
        }
        if (approvalLimitService != null && approvedBy != null) {
            BigDecimal amt = BigDecimal.valueOf(withdrawal.getAmount());
            approvalLimitService.validateLimit(approvedBy,
                    ApprovalTransactionType.WITHDRAWAL_APPROVE,
                    amt, withdrawal.getId().toString(), null);
        }
        withdrawal.setStatus(requiresDisbursement() ? WithdrawalStatus.APPROVED : WithdrawalStatus.POSTED);
        withdrawal.setApprovedBy(approvedBy);
        withdrawal.setApprovedAt(System.currentTimeMillis());
        Withdrawal saved = withdrawalRepository.save(withdrawal);
        
        // Notify Requester
        notificationService.notifyUser(saved.getRequestedBy(), "WITHDRAWAL_APPROVED",
                "Withdrawal approved",
                "The withdrawal of " + saved.getAmount() + " requested by you was approved.",
                "WITHDRAWAL", saved.getId());

        if (requiresDisbursement()) {
            // Notify Disbursement Officers
            notificationService.notifyApprovers("WITHDRAWAL_DISBURSE", "WITHDRAWAL_APPROVED",
                    "Withdrawal approved - ready for disbursement",
                    "A withdrawal of " + saved.getAmount() + " was approved and is ready for disbursement.",
                    "WITHDRAWAL", saved.getId());
            return saved;
        }

        postToLedger(saved, saved.getDate());
        return saved;
    }

    /**
     * Disburses an APPROVED withdrawal, posting it to the ledger.
     */
    @Transactional
    public Withdrawal disburseWithdrawal(UUID id, UUID disbursedBy, String referenceNo) {
        Withdrawal withdrawal = getWithdrawal(id);
        WithdrawalStatus status = WithdrawalStatus.resolve(withdrawal.getStatus());
        if (!status.canDisburse()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Only APPROVED withdrawals can be disbursed");
        }
        if (approvalLimitService != null && disbursedBy != null) {
            BigDecimal amt = BigDecimal.valueOf(withdrawal.getAmount());
            approvalLimitService.validateLimit(disbursedBy,
                    ApprovalTransactionType.WITHDRAWAL_DISBURSE,
                    amt, withdrawal.getId().toString(), referenceNo);
        }
        long now = System.currentTimeMillis();
        withdrawal.setStatus(WithdrawalStatus.DISBURSED);
        withdrawal.setDisbursedBy(disbursedBy);
        withdrawal.setDisbursedAt(now);
        withdrawal.setDisbursedReference(referenceNo);
        Withdrawal saved = withdrawalRepository.save(withdrawal);
        postToLedger(saved, now);

        // Notify Requester
        notificationService.notifyUser(saved.getRequestedBy(), "WITHDRAWAL_DISBURSED",
                "Withdrawal disbursed",
                "The withdrawal of " + saved.getAmount() + " requested by you was disbursed.",
                "WITHDRAWAL", saved.getId());

        // Notify Approver
        notificationService.notifyUser(saved.getApprovedBy(), "WITHDRAWAL_DISBURSED",
                "Withdrawal disbursed",
                "The withdrawal of " + saved.getAmount() + " approved by you has been disbursed.",
                "WITHDRAWAL", saved.getId());

        // Notify Approvers group
        notificationService.notifyApprovers("WITHDRAWAL_APPROVE", "WITHDRAWAL_DISBURSED",
                "Withdrawal disbursed",
                "Withdrawal of " + saved.getAmount() + " has been disbursed.",
                "WITHDRAWAL", saved.getId());

        return saved;
    }

    /**
     * Rejects a PENDING withdrawal. No ledger entries are created.
     */
    @Transactional
    public Withdrawal rejectWithdrawal(UUID id) {
        return rejectWithdrawal(id, null);
    }

    @Transactional
    public Withdrawal rejectWithdrawal(UUID id, UUID rejectedBy) {
        Withdrawal withdrawal = getWithdrawal(id);
        WithdrawalStatus status = WithdrawalStatus.resolve(withdrawal.getStatus());
        if (!status.canReject()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Only PENDING withdrawals can be rejected");
        }
        withdrawal.setStatus(WithdrawalStatus.REJECTED);
        withdrawal.setRejectedBy(rejectedBy);
        withdrawal.setRejectedAt(System.currentTimeMillis());
        Withdrawal saved = withdrawalRepository.save(withdrawal);
        notificationService.notifyUser(saved.getRequestedBy(), "WITHDRAWAL_REJECTED",
                "Withdrawal rejected",
                "The withdrawal of " + saved.getAmount() + " requested by you was rejected.",
                "WITHDRAWAL", saved.getId());
        return saved;
    }

    /**
     * Updates a non-POSTED withdrawal, re-posting to the ledger when the result
     * transitions to POSTED. POSTED records are locked.
     */
    @Transactional
    public Withdrawal updateWithdrawal(UUID id, Withdrawal incoming) {
        Withdrawal existing = getWithdrawal(id);
        WithdrawalStatus status = WithdrawalStatus.resolve(existing.getStatus());
        if (!status.canEdit()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "POSTED and DISBURSED withdrawals cannot be edited; reverse or delete them instead");
        }
        validateWithdrawal(incoming);
        validateBalance(incoming);
        existing.setMemberId(incoming.getMemberId());
        existing.setAmount(incoming.getAmount());
        existing.setDate(incoming.getDate());
        existing.setFtp(incoming.getFtp());
        existing.setSavingTypeId(incoming.getSavingTypeId() != null ? incoming.getSavingTypeId() : incoming.getSavingType());
        existing.setBankId(incoming.getBankId() != null ? incoming.getBankId() : incoming.getAccountId());
        existing.setRemark(incoming.getRemark());
        existing.setServiceFee(incoming.getServiceFee());

        WithdrawalStatus effective = incoming.getStatus() != null ? incoming.getStatus() : status;
        existing.setStatus(effective);
        Withdrawal saved = withdrawalRepository.save(existing);
        if (effective.postsToLedger()) {
            postToLedger(saved, saved.getDate());
        }
        return saved;
    }

    @Transactional
    public void deleteWithdrawal(UUID id) {
        Withdrawal existing = getWithdrawal(id);
        WithdrawalStatus status = WithdrawalStatus.resolve(existing.getStatus());
        if (!status.canDelete()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "POSTED and DISBURSED withdrawals cannot be deleted; reverse them first");
        }
        withdrawalRepository.deleteById(id);
    }

    private Withdrawal getWithdrawal(UUID id) {
        return withdrawalRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Withdrawal not found"));
    }

    private void postToLedger(Withdrawal withdrawal, long postingDate) {
        journalEntryService.deleteEntriesByTargetId(withdrawal.getId());
        savingRepository.deleteByWithdrawalId(withdrawal.getId());

        UUID savingTypeId = withdrawal.getSavingTypeId() != null ? withdrawal.getSavingTypeId() : withdrawal.getSavingType();
        UUID savingAccountId = null;
        if (savingTypeId != null) {
            savingAccountId = savingTypeRepository.findById(savingTypeId)
                    .map(SavingType::getAccountId)
                    .orElse(null);
        }

        UUID bankAccountId = withdrawal.getBankId();
        double amount = withdrawal.getAmount() != null ? withdrawal.getAmount() : 0.0;
        double serviceFee = withdrawal.getServiceFee() != null ? withdrawal.getServiceFee() : 0.0;
        String ftp = withdrawal.getFtp() != null ? withdrawal.getFtp() : "";

        if (savingAccountId != null && amount > 0) {
            journalEntryService.recordDebitEntry(
                    savingAccountId, withdrawal.getId(), ftp, postingDate,
                    "Member withdrawal", amount);
        }

        double netCashOut = amount - serviceFee;
        if (bankAccountId != null && netCashOut > 0) {
            journalEntryService.recordCreditEntry(
                    bankAccountId, withdrawal.getId(), ftp, postingDate,
                    "Member withdrawal disbursement", netCashOut);
        }

        if (serviceFee > 0) {
            String serviceFeeAccount = settingRepository.findByKey("withdrawal_service_fee_account_id")
                    .map(s -> s.getValue())
                    .orElse(null);
            if (serviceFeeAccount != null) {
                journalEntryService.recordCreditEntry(
                        UUID.fromString(serviceFeeAccount), withdrawal.getId(), ftp, postingDate,
                        "Withdrawal service fee", serviceFee);
            }
        }

        Saving negative = new Saving();
        negative.setMemberId(withdrawal.getMemberId());
        negative.setSavingAmount(-amount);
        negative.setSavingDate(postingDate);
        negative.setFtp(ftp);
        negative.setSavingType(savingTypeId);
        negative.setAccountId(savingAccountId);
        negative.setRemark("Withdrawal: " + (withdrawal.getRemark() != null ? withdrawal.getRemark() : ""));
        negative.setWithdrawalId(withdrawal.getId());
        negative.setStatus(SavingStatus.POSTED);
        negative.setCreatedAt(System.currentTimeMillis());
        savingRepository.save(negative);
    }
}
