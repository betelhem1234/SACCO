package com.example.ngrxcrud.api.service;

import com.example.ngrxcrud.api.dto.MakerCheckerDto;
import com.example.ngrxcrud.api.model.*;
import com.example.ngrxcrud.api.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@RequiredArgsConstructor
public class MakerCheckerService {

    private final SavingRepository savingRepository;
    private final WithdrawalRepository withdrawalRepository;
    private final SharePurchaseRepository sharePurchaseRepository;
    private final LoanRequestRepository loanRequestRepository;
    private final TransferRepository transferRepository;
    private final ExpenseRequestRepository expenseRequestRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public MakerCheckerDto.DashboardResponse getDashboardData(String startDateStr, String endDateStr, String makerIdStr, String checkerIdStr) {
        
        long startMillis = 0;
        long endMillis = Long.MAX_VALUE;

        if (startDateStr != null && !startDateStr.isBlank()) {
            LocalDate sd = LocalDate.parse(startDateStr, DateTimeFormatter.ISO_DATE);
            startMillis = sd.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } else {
            // Default to today if no date is provided
            startMillis = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        }
        
        if (endDateStr != null && !endDateStr.isBlank()) {
            LocalDate ed = LocalDate.parse(endDateStr, DateTimeFormatter.ISO_DATE);
            endMillis = ed.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } else if (startDateStr == null || startDateStr.isBlank()) {
            endMillis = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        }

        final long start = startMillis;
        final long end = endMillis;

        UUID filterMakerId = safeUuid(makerIdStr);
        UUID filterCheckerId = safeUuid(checkerIdStr);

        final long[] totalPendingHolder = {0};
        final long[] totalRequestedHolder = {0};
        final long[] totalApprovedHolder = {0};
        final long[] totalRejectedHolder = {0};

        Map<UUID, Long> makerCounts = new HashMap<>();
        Map<UUID, Long> checkerCounts = new HashMap<>();
        List<MakerCheckerDto.TransactionItem> transactionList = new ArrayList<>();

        class Processor {
            void process(String moduleId, String description, Double amount, String status, Long createdAt, Long approvedAt, Long rejectedAt, UUID requestedBy, UUID approvedBy, UUID rejectedBy, String txId) {
                
                boolean isPending = "PENDING".equalsIgnoreCase(status) || "SUBMITTED".equalsIgnoreCase(status);
                boolean isApproved = "POSTED".equalsIgnoreCase(status) || "APPROVED".equalsIgnoreCase(status) || "DISBURSED".equalsIgnoreCase(status);
                boolean isRejected = "REJECTED".equalsIgnoreCase(status);

                long reqTime = createdAt != null ? createdAt : 0;
                long actTime = isApproved ? (approvedAt != null ? approvedAt : 0) : (isRejected ? (rejectedAt != null ? rejectedAt : 0) : 0);

                // Does it fall in the date range?
                // For pending: must have been requested in the range
                // For processed: must have been processed in the range OR requested in the range
                boolean inRange = false;
                if (isPending) {
                    if (reqTime >= start && reqTime < end) inRange = true;
                } else {
                    if (actTime >= start && actTime < end) inRange = true;
                    else if (reqTime >= start && reqTime < end) inRange = true;
                }

                if (!inRange) return;

                // Maker / Checker filters
                if (filterMakerId != null && !filterMakerId.equals(requestedBy)) return;
                
                UUID activeChecker = isApproved ? approvedBy : (isRejected ? rejectedBy : null);
                if (filterCheckerId != null && !filterCheckerId.equals(activeChecker)) return;

                // Add to list
                MakerCheckerDto.TransactionItem pt = new MakerCheckerDto.TransactionItem();
                pt.setTransactionId(txId);
                pt.setModule(moduleId);
                pt.setDescription(description);
                pt.setAmount(amount != null ? amount : 0.0);
                pt.setRequestedAt(reqTime);
                pt.setActionAt(actTime > 0 ? actTime : null);
                pt.setStatus(status);

                if (requestedBy != null) {
                    pt.setMakerId(requestedBy.toString());
                    userRepository.findById(requestedBy).ifPresent(u -> pt.setMakerName(u.getFullName()));
                } else {
                    pt.setMakerName("Unknown");
                }
                
                if (activeChecker != null) {
                    pt.setCheckerId(activeChecker.toString());
                    userRepository.findById(activeChecker).ifPresent(u -> pt.setCheckerName(u.getFullName()));
                }

                transactionList.add(pt);

                // Update KPIs and Productivity based strictly on actions in the period
                if (isPending && reqTime >= start && reqTime < end) {
                    totalPendingHolder[0]++;
                }
                
                if (reqTime >= start && reqTime < end) {
                    totalRequestedHolder[0]++;
                    if (requestedBy != null) makerCounts.put(requestedBy, makerCounts.getOrDefault(requestedBy, 0L) + 1);
                }

                if (isApproved && actTime >= start && actTime < end) {
                    totalApprovedHolder[0]++;
                    if (approvedBy != null) checkerCounts.put(approvedBy, checkerCounts.getOrDefault(approvedBy, 0L) + 1);
                }

                if (isRejected && actTime >= start && actTime < end) {
                    totalRejectedHolder[0]++;
                    if (rejectedBy != null) checkerCounts.put(rejectedBy, checkerCounts.getOrDefault(rejectedBy, 0L) + 1);
                }
            }
        }
        
        Processor p = new Processor();

        for (Saving s : savingRepository.findAll()) {
            p.process("SAVING", "Saving Deposit", s.getSavingAmount(), safeEnum(s.getStatus()), s.getCreatedAt(), s.getApprovedAt(), s.getRejectedAt(), s.getRequestedBy(), s.getApprovedBy(), s.getRejectedBy(), s.getId().toString());
        }
        for (Withdrawal w : withdrawalRepository.findAll()) {
            p.process("WITHDRAWAL", "Withdrawal Request", w.getAmount(), safeEnum(w.getStatus()), w.getCreatedAt(), w.getApprovedAt(), w.getRejectedAt(), w.getRequestedBy(), w.getApprovedBy(), w.getRejectedBy(), w.getId().toString());
        }
        for (SharePurchase sp : sharePurchaseRepository.findAll()) {
            p.process("SHARE_PURCHASE", "Share Purchase", sp.getTotalAmount(), safeEnum(sp.getStatus()), sp.getCreatedAt(), sp.getApprovedAt(), sp.getRejectedAt(), sp.getRequestedBy(), sp.getApprovedBy(), sp.getRejectedBy(), sp.getId().toString());
        }
        for (LoanRequest lr : loanRequestRepository.findAll()) {
            p.process("LOAN", "Loan Request", lr.getRequestedAmount() != null ? lr.getRequestedAmount().doubleValue() : 0.0, lr.getStatus() == null ? "UNKNOWN" : lr.getStatus(), lr.getCreatedAt(), lr.getApprovedAt(), lr.getRejectedAt(), lr.getMemberId(), lr.getApprovedBy(), lr.getRejectedBy(), lr.getId().toString());
        }
        for (Transfer t : transferRepository.findAll()) {
            p.process("TRANSFER", "Account Transfer", t.getAmount(), safeEnum(t.getStatus()), t.getCreatedAt(), t.getApprovedAt(), t.getRejectedAt(), t.getRequestedBy(), t.getApprovedBy(), t.getRejectedBy(), t.getId().toString());
        }
        for (ExpenseRequest e : expenseRequestRepository.findAll()) {
            p.process("EXPENSE", e.getTitle(), e.getAmount(), e.getStatus() == null ? "UNKNOWN" : e.getStatus(), e.getCreatedAt(), e.getApprovedDate(), null, safeUuid(e.getRequestedBy()), safeUuid(e.getApprovedBy()), null, e.getId().toString());
        }

        List<MakerCheckerDto.UserProductivity> makers = new ArrayList<>();
        makerCounts.forEach((userId, count) -> {
            userRepository.findById(userId).ifPresent(u -> {
                makers.add(new MakerCheckerDto.UserProductivity(userId.toString(), u.getUsername(), u.getFullName(), count));
            });
        });
        
        List<MakerCheckerDto.UserProductivity> checkers = new ArrayList<>();
        checkerCounts.forEach((userId, count) -> {
            userRepository.findById(userId).ifPresent(u -> {
                checkers.add(new MakerCheckerDto.UserProductivity(userId.toString(), u.getUsername(), u.getFullName(), count));
            });
        });

        makers.sort(Comparator.comparing(MakerCheckerDto.UserProductivity::getCount).reversed());
        checkers.sort(Comparator.comparing(MakerCheckerDto.UserProductivity::getCount).reversed());
        transactionList.sort(Comparator.comparing(MakerCheckerDto.TransactionItem::getRequestedAt).reversed());

        return MakerCheckerDto.DashboardResponse.builder()
                .kpis(MakerCheckerDto.KpiSummary.builder()
                        .totalPending(totalPendingHolder[0])
                        .totalRequested(totalRequestedHolder[0])
                        .totalApproved(totalApprovedHolder[0])
                        .totalRejected(totalRejectedHolder[0])
                        .build())
                .makerProductivity(makers)
                .checkerProductivity(checkers)
                .transactions(transactionList)
                .build();
    }

    private String safeEnum(Enum<?> e) {
        return e == null ? "UNKNOWN" : e.name();
    }

    private UUID safeUuid(String id) {
        if (id == null || id.isBlank()) return null;
        try {
            return UUID.fromString(id);
        } catch (Exception e) {
            return null;
        }
    }
}
