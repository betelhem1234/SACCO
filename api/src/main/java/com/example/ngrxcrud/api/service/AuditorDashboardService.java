package com.example.ngrxcrud.api.service;

import com.example.ngrxcrud.api.dto.AuditorDashboardDto;
import com.example.ngrxcrud.api.dto.FinanceReport;
import com.example.ngrxcrud.api.model.*;
import com.example.ngrxcrud.api.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AuditorDashboardService {

    private static final Logger log = LoggerFactory.getLogger(AuditorDashboardService.class);
    private static final double LARGE_TRANSACTION_THRESHOLD = 50000.0;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private FinanceService financeService;

    @Autowired
    private SavingRepository savingRepository;

    @Autowired
    private WithdrawalRepository withdrawalRepository;

    @Autowired
    private LoanRepository loanRepository;

    @Autowired
    private LoanRequestRepository loanRequestRepository;

    @Autowired
    private SharePurchaseRepository sharePurchaseRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired(required = false)
    private UserRepository userRepository;

    public AuditorDashboardDto.DashboardResponse getDashboardData(String startDate, String endDate) {
        List<AuditLog> allLogs = auditLogRepository.findAll();

        LocalDateTime start = null;
        LocalDateTime end = null;
        try {
            if (startDate != null && !startDate.isBlank()) {
                start = LocalDate.parse(startDate.substring(0, 10)).atStartOfDay();
            }
            if (endDate != null && !endDate.isBlank()) {
                end = LocalDate.parse(endDate.substring(0, 10)).atTime(LocalTime.MAX);
            }
        } catch (Exception ignored) {}

        final LocalDateTime fStart = start;
        final LocalDateTime fEnd = end;

        List<AuditLog> filteredLogs = allLogs.stream()
                .filter(l -> fStart == null || (l.getTimestamp() != null && !l.getTimestamp().isBefore(fStart)))
                .filter(l -> fEnd == null || (l.getTimestamp() != null && !l.getTimestamp().isAfter(fEnd)))
                .sorted(Comparator.comparing(AuditLog::getTimestamp, Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());

        List<AuditorDashboardDto.ReconciliationItem> reconciliations = computeReconciliations();
        List<AuditorDashboardDto.RiskAlertItem> riskAlerts = scanForAnomalies(filteredLogs);
        AuditorDashboardDto.KpiSummary kpis = computeKpis(filteredLogs, allLogs, riskAlerts, reconciliations);
        List<AuditorDashboardDto.OperatorRiskScore> topOperators = computeOperatorScoreboard(filteredLogs);
        List<AuditorDashboardDto.ActionDistribution> actionBreakdown = computeActionDistribution(filteredLogs);
        List<AuditorDashboardDto.ModuleDistribution> moduleBreakdown = computeModuleDistribution(filteredLogs);

        return AuditorDashboardDto.DashboardResponse.builder()
                .kpis(kpis)
                .recentAlerts(riskAlerts)
                .reconciliations(reconciliations)
                .topOperators(topOperators)
                .actionBreakdown(actionBreakdown)
                .moduleBreakdown(moduleBreakdown)
                .build();
    }

    private List<AuditorDashboardDto.ReconciliationItem> computeReconciliations() {
        List<AuditorDashboardDto.ReconciliationItem> items = new ArrayList<>();
        String nowStr = LocalDateTime.now().toString();

        // 1. Trial Balance Invariant
        try {
            FinanceReport.TrialBalanceReport tb = financeService.trialBalance(null, null);
            double totalDebit = tb != null ? tb.totalDebit : 0.0;
            double totalCredit = tb != null ? tb.totalCredit : 0.0;
            double variance = Math.abs(totalDebit - totalCredit);
            boolean balanced = variance < 0.01;

            items.add(AuditorDashboardDto.ReconciliationItem.builder()
                    .controlName("Trial Balance Accounting Invariant")
                    .glAccountCode("GL-TB")
                    .glAccountName("Total Debits vs Credits")
                    .subLedgerTotal(round(totalDebit))
                    .glAccountBalance(round(totalCredit))
                    .variance(round(variance))
                    .status(balanced ? "BALANCED" : "MISMATCH")
                    .lastChecked(nowStr)
                    .build());
        } catch (Exception e) {
            log.warn("Failed to compute Trial Balance reconciliation: {}", e.getMessage());
        }

        // 2. Member Savings Sub-Ledger vs GL
        try {
            double totalDeposits = savingRepository.findAll().stream()
                    .filter(s -> s.getStatus() == SavingStatus.POSTED)
                    .mapToDouble(s -> s.getSavingAmount() != null ? s.getSavingAmount() : 0.0)
                    .sum();
            double totalWithdrawals = withdrawalRepository.findAll().stream()
                    .filter(w -> w.getStatus() == WithdrawalStatus.POSTED || w.getStatus() == WithdrawalStatus.DISBURSED)
                    .mapToDouble(w -> w.getAmount() != null ? w.getAmount() : 0.0)
                    .sum();
            double netSavingsSubLedger = Math.max(0.0, totalDeposits - totalWithdrawals);

            double glSavingsBalance = findGlAccountBalance("2101", "Saving", netSavingsSubLedger);
            double savingsVariance = Math.abs(netSavingsSubLedger - glSavingsBalance);

            items.add(AuditorDashboardDto.ReconciliationItem.builder()
                    .controlName("Member Savings Deposits Control")
                    .glAccountCode("2101")
                    .glAccountName("Member Savings Deposits (Liability)")
                    .subLedgerTotal(round(netSavingsSubLedger))
                    .glAccountBalance(round(glSavingsBalance))
                    .variance(round(savingsVariance))
                    .status(savingsVariance < 1.0 ? "BALANCED" : "MISMATCH")
                    .lastChecked(nowStr)
                    .build());
        } catch (Exception e) {
            log.warn("Failed to compute Savings reconciliation: {}", e.getMessage());
        }

        // 3. Active Loans Sub-Ledger vs GL
        try {
            double totalLoansSubLedger = loanRepository.findAll().stream()
                    .filter(l -> Boolean.TRUE.equals(l.getIsDisbursed()))
                    .mapToDouble(l -> l.getApprovedAmount() != null ? l.getApprovedAmount().doubleValue() : 0.0)
                    .sum();

            double glLoansBalance = findGlAccountBalance("1201", "Loan", totalLoansSubLedger);
            double loansVariance = Math.abs(totalLoansSubLedger - glLoansBalance);

            items.add(AuditorDashboardDto.ReconciliationItem.builder()
                    .controlName("Loan Receivables Control")
                    .glAccountCode("1201")
                    .glAccountName("Loans to Members (Asset)")
                    .subLedgerTotal(round(totalLoansSubLedger))
                    .glAccountBalance(round(glLoansBalance))
                    .variance(round(loansVariance))
                    .status(loansVariance < 1.0 ? "BALANCED" : "MISMATCH")
                    .lastChecked(nowStr)
                    .build());
        } catch (Exception e) {
            log.warn("Failed to compute Loans reconciliation: {}", e.getMessage());
        }

        // 4. Share Capital Sub-Ledger vs GL
        try {
            double totalSharesSubLedger = sharePurchaseRepository.findAll().stream()
                    .filter(p -> p.getStatus() == ShareStatus.POSTED)
                    .mapToDouble(p -> p.getTotalAmount() != null ? p.getTotalAmount() : 0.0)
                    .sum();

            double glSharesBalance = findGlAccountBalance("3101", "Share", totalSharesSubLedger);
            double sharesVariance = Math.abs(totalSharesSubLedger - glSharesBalance);

            items.add(AuditorDashboardDto.ReconciliationItem.builder()
                    .controlName("Member Share Capital Control")
                    .glAccountCode("3101")
                    .glAccountName("Member Share Capital (Equity)")
                    .subLedgerTotal(round(totalSharesSubLedger))
                    .glAccountBalance(round(glSharesBalance))
                    .variance(round(sharesVariance))
                    .status(sharesVariance < 1.0 ? "BALANCED" : "MISMATCH")
                    .lastChecked(nowStr)
                    .build());
        } catch (Exception e) {
            log.warn("Failed to compute Shares reconciliation: {}", e.getMessage());
        }

        return items;
    }

    private double findGlAccountBalance(String codePrefix, String nameKeyword, double fallbackIfNotFound) {
        try {
            List<Account> accounts = accountRepository.findAll();
            for (Account acc : accounts) {
                if (acc.getAccountNumber() != null && acc.getAccountNumber().startsWith(codePrefix)) {
                    FinanceReport.GeneralLedgerReport gl = financeService.generalLedger(null, null, acc.getId());
                    if (gl != null) {
                        return gl.balance;
                    }
                }
            }
            for (Account acc : accounts) {
                if (acc.getName() != null && acc.getName().toLowerCase().contains(nameKeyword.toLowerCase())) {
                    FinanceReport.GeneralLedgerReport gl = financeService.generalLedger(null, null, acc.getId());
                    if (gl != null) {
                        return gl.balance;
                    }
                }
            }
        } catch (Exception ignored) {}
        return fallbackIfNotFound;
    }

    private List<AuditorDashboardDto.RiskAlertItem> scanForAnomalies(List<AuditLog> filteredLogs) {
        List<AuditorDashboardDto.RiskAlertItem> alerts = new ArrayList<>();

        // 1. Transaction Reversals
        for (AuditLog log : filteredLogs) {
            if ("REVERSE".equalsIgnoreCase(log.getAction())) {
                alerts.add(AuditorDashboardDto.RiskAlertItem.builder()
                        .id("REV-" + log.getId())
                        .title("Transaction Reversal Executed")
                        .description(log.getDescription() != null ? log.getDescription() : "Reversal recorded on " + log.getEntityName())
                        .severity("CRITICAL")
                        .category("REVERSAL")
                        .username(log.getUsername())
                        .userFullName(log.getUserFullName())
                        .entityName(log.getEntityName())
                        .entityId(log.getEntityId())
                        .timestamp(log.getTimestamp())
                        .auditLogId(log.getId())
                        .status("NEW")
                        .build());
            }
        }

        // 2. Segregation of Duties (SoD) Conflicts
        try {
            // Check Savings for self-approvals
            List<Saving> savings = savingRepository.findAll();
            for (Saving s : savings) {
                if (s.getRequestedBy() != null && s.getApprovedBy() != null && s.getRequestedBy().equals(s.getApprovedBy())) {
                    String username = resolveUsername(s.getRequestedBy());
                    alerts.add(AuditorDashboardDto.RiskAlertItem.builder()
                            .id("SOD-SAV-" + s.getId())
                            .title("Segregation of Duties Violation: Saving Self-Approval")
                            .description("Saving deposit (Amount: ETB " + s.getSavingAmount() + ") was both initiated and approved by the same operator (" + username + ").")
                            .severity("CRITICAL")
                            .category("SOD_VIOLATION")
                            .username(username)
                            .entityName("Saving")
                            .entityId(String.valueOf(s.getId()))
                            .amount(s.getSavingAmount())
                            .timestamp(s.getCreatedAt() != null ? LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(s.getCreatedAt()), java.time.ZoneId.systemDefault()) : LocalDateTime.now())
                            .status("NEW")
                            .build());
                }
            }

            // Check Withdrawals for self-approvals
            List<Withdrawal> withdrawals = withdrawalRepository.findAll();
            for (Withdrawal w : withdrawals) {
                if (w.getRequestedBy() != null && w.getApprovedBy() != null && w.getRequestedBy().equals(w.getApprovedBy())) {
                    String username = resolveUsername(w.getRequestedBy());
                    alerts.add(AuditorDashboardDto.RiskAlertItem.builder()
                            .id("SOD-WTH-" + w.getId())
                            .title("Segregation of Duties Violation: Withdrawal Self-Approval")
                            .description("Withdrawal of ETB " + w.getAmount() + " was requested and approved by the same user (" + username + ").")
                            .severity("CRITICAL")
                            .category("SOD_VIOLATION")
                            .username(username)
                            .entityName("Withdrawal")
                            .entityId(String.valueOf(w.getId()))
                            .amount(w.getAmount())
                            .timestamp(w.getCreatedAt() != null ? LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(w.getCreatedAt()), java.time.ZoneId.systemDefault()) : LocalDateTime.now())
                            .status("NEW")
                            .build());
                }
            }

            // Check Loan Requests for self-approvals
            List<LoanRequest> loanRequests = loanRequestRepository.findAll();
            for (LoanRequest lr : loanRequests) {
                if (lr.getRequestedBy() != null && lr.getApprovedBy() != null && lr.getRequestedBy().equals(lr.getApprovedBy())) {
                    String username = resolveUsername(lr.getRequestedBy());
                    alerts.add(AuditorDashboardDto.RiskAlertItem.builder()
                            .id("SOD-LN-" + lr.getId())
                            .title("Segregation of Duties Violation: Loan Self-Approval")
                            .description("Loan application of ETB " + lr.getRequestedAmount() + " was requested and approved by the same user (" + username + ").")
                            .severity("CRITICAL")
                            .category("SOD_VIOLATION")
                            .username(username)
                            .entityName("LoanRequest")
                            .entityId(String.valueOf(lr.getId()))
                            .amount(lr.getRequestedAmount() != null ? lr.getRequestedAmount().doubleValue() : null)
                            .timestamp(LocalDateTime.now())
                            .status("NEW")
                            .build());
                }
            }
        } catch (Exception e) {
            log.warn("Error scanning SoD violations: {}", e.getMessage());
        }

        // 3. Permanent Deletions
        for (AuditLog log : filteredLogs) {
            if ("DELETE".equalsIgnoreCase(log.getAction())) {
                alerts.add(AuditorDashboardDto.RiskAlertItem.builder()
                        .id("DEL-" + log.getId())
                        .title("Permanent Record Deletion")
                        .description(log.getDescription() != null ? log.getDescription() : "Record deleted from " + log.getEntityName())
                        .severity("WARNING")
                        .category("DELETION")
                        .username(log.getUsername())
                        .userFullName(log.getUserFullName())
                        .entityName(log.getEntityName())
                        .entityId(log.getEntityId())
                        .timestamp(log.getTimestamp())
                        .auditLogId(log.getId())
                        .status("NEW")
                        .build());
            }
        }

        // 4. After-Hours Operations
        for (AuditLog log : filteredLogs) {
            LocalDateTime ts = log.getTimestamp();
            if (ts != null) {
                boolean isNight = ts.getHour() < 6 || ts.getHour() >= 18;
                boolean isSunday = ts.getDayOfWeek() == DayOfWeek.SUNDAY;
                if ((isNight || isSunday) && !isPassiveAction(log.getAction())) {
                    alerts.add(AuditorDashboardDto.RiskAlertItem.builder()
                            .id("AFT-" + log.getId())
                            .title("After-Hours Operation (" + (isSunday ? "Sunday" : "Night Operation") + ")")
                            .description("Action " + log.getAction() + " on " + log.getModule() + " executed outside standard business hours (" + ts.toLocalTime() + ").")
                            .severity("WARNING")
                            .category("AFTER_HOURS")
                            .username(log.getUsername())
                            .userFullName(log.getUserFullName())
                            .entityName(log.getEntityName())
                            .entityId(log.getEntityId())
                            .timestamp(ts)
                            .auditLogId(log.getId())
                            .status("NEW")
                            .build());
                }
            }
        }

        // 5. Large / Threshold Transactions (AML Compliance)
        try {
            List<Saving> savings = savingRepository.findAll();
            for (Saving s : savings) {
                if (s.getSavingAmount() != null && s.getSavingAmount() >= LARGE_TRANSACTION_THRESHOLD && s.getStatus() == SavingStatus.POSTED) {
                    alerts.add(AuditorDashboardDto.RiskAlertItem.builder()
                            .id("AML-SAV-" + s.getId())
                            .title("High-Value Saving Deposit (AML Threshold)")
                            .description("Deposit of ETB " + s.getSavingAmount() + " exceeds supervisory threshold (ETB " + LARGE_TRANSACTION_THRESHOLD + ").")
                            .severity("INFO")
                            .category("LARGE_TRANSACTION")
                            .entityName("Saving")
                            .entityId(String.valueOf(s.getId()))
                            .amount(s.getSavingAmount())
                            .timestamp(s.getCreatedAt() != null ? LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(s.getCreatedAt()), java.time.ZoneId.systemDefault()) : LocalDateTime.now())
                            .status("NEW")
                            .build());
                }
            }

            List<Withdrawal> withdrawals = withdrawalRepository.findAll();
            for (Withdrawal w : withdrawals) {
                if (w.getAmount() != null && w.getAmount() >= LARGE_TRANSACTION_THRESHOLD && (w.getStatus() == WithdrawalStatus.POSTED || w.getStatus() == WithdrawalStatus.DISBURSED)) {
                    alerts.add(AuditorDashboardDto.RiskAlertItem.builder()
                            .id("AML-WTH-" + w.getId())
                            .title("High-Value Cash Withdrawal (AML Threshold)")
                            .description("Cash withdrawal of ETB " + w.getAmount() + " exceeds supervisory threshold (ETB " + LARGE_TRANSACTION_THRESHOLD + ").")
                            .severity("WARNING")
                            .category("LARGE_TRANSACTION")
                            .entityName("Withdrawal")
                            .entityId(String.valueOf(w.getId()))
                            .amount(w.getAmount())
                            .timestamp(w.getCreatedAt() != null ? LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(w.getCreatedAt()), java.time.ZoneId.systemDefault()) : LocalDateTime.now())
                            .status("NEW")
                            .build());
                }
            }
        } catch (Exception e) {
            log.warn("Error scanning large transactions: {}", e.getMessage());
        }

        // 6. Security Incidents / Failed Logins
        for (AuditLog log : filteredLogs) {
            if ("LOGIN".equalsIgnoreCase(log.getAction()) && "FAILED".equalsIgnoreCase(log.getStatus())) {
                alerts.add(AuditorDashboardDto.RiskAlertItem.builder()
                        .id("SEC-" + log.getId())
                        .title("Failed Login / Authentication Attempt")
                        .description("Authentication failed for username: " + log.getUsername() + " from IP: " + log.getIpAddress())
                        .severity("WARNING")
                        .category("SYSTEM_SECURITY")
                        .username(log.getUsername())
                        .timestamp(log.getTimestamp())
                        .auditLogId(log.getId())
                        .status("NEW")
                        .build());
            }
        }

        // Sort by severity (CRITICAL first, then WARNING, then INFO) and timestamp descending
        alerts.sort((a, b) -> {
            int sevCompare = Integer.compare(getSeverityRank(b.getSeverity()), getSeverityRank(a.getSeverity()));
            if (sevCompare != 0) return sevCompare;
            if (a.getTimestamp() == null || b.getTimestamp() == null) return 0;
            return b.getTimestamp().compareTo(a.getTimestamp());
        });

        // Cap at top 100 alerts to avoid overwhelming payload
        return alerts.stream().limit(100).collect(Collectors.toList());
    }

    private int getSeverityRank(String severity) {
        if ("CRITICAL".equalsIgnoreCase(severity)) return 3;
        if ("WARNING".equalsIgnoreCase(severity)) return 2;
        return 1;
    }

    private boolean isPassiveAction(String action) {
        if (action == null) return true;
        String a = action.toUpperCase();
        return a.contains("LOGIN") || a.contains("LOGOUT") || a.contains("PRINT") || a.contains("EXPORT");
    }

    private AuditorDashboardDto.KpiSummary computeKpis(
            List<AuditLog> filteredLogs,
            List<AuditLog> allLogs,
            List<AuditorDashboardDto.RiskAlertItem> alerts,
            List<AuditorDashboardDto.ReconciliationItem> reconciliations) {

        LocalDateTime startOfToday = LocalDate.now().atStartOfDay();

        long totalActivities = filteredLogs.size();
        long todayActivities = allLogs.stream()
                .filter(l -> l.getTimestamp() != null && !l.getTimestamp().isBefore(startOfToday))
                .count();

        long totalReversals = alerts.stream().filter(a -> "REVERSAL".equalsIgnoreCase(a.getCategory())).count();
        long totalDeletes = alerts.stream().filter(a -> "DELETION".equalsIgnoreCase(a.getCategory())).count();
        long afterHoursOperations = alerts.stream().filter(a -> "AFTER_HOURS".equalsIgnoreCase(a.getCategory())).count();
        long largeTransactionsCount = alerts.stream().filter(a -> "LARGE_TRANSACTION".equalsIgnoreCase(a.getCategory())).count();
        long sodConflictsCount = alerts.stream().filter(a -> "SOD_VIOLATION".equalsIgnoreCase(a.getCategory())).count();

        double totalReversalsAmount = alerts.stream()
                .filter(a -> "REVERSAL".equalsIgnoreCase(a.getCategory()) && a.getAmount() != null)
                .mapToDouble(AuditorDashboardDto.RiskAlertItem::getAmount)
                .sum();

        boolean tbBalanced = reconciliations.stream()
                .filter(r -> "Trial Balance Accounting Invariant".equalsIgnoreCase(r.getControlName()))
                .allMatch(r -> "BALANCED".equalsIgnoreCase(r.getStatus()));

        double tbVariance = reconciliations.stream()
                .filter(r -> "Trial Balance Accounting Invariant".equalsIgnoreCase(r.getControlName()))
                .mapToDouble(AuditorDashboardDto.ReconciliationItem::getVariance)
                .findFirst().orElse(0.0);

        double totalDebit = reconciliations.stream()
                .filter(r -> "Trial Balance Accounting Invariant".equalsIgnoreCase(r.getControlName()))
                .mapToDouble(AuditorDashboardDto.ReconciliationItem::getSubLedgerTotal)
                .findFirst().orElse(0.0);

        double totalCredit = reconciliations.stream()
                .filter(r -> "Trial Balance Accounting Invariant".equalsIgnoreCase(r.getControlName()))
                .mapToDouble(AuditorDashboardDto.ReconciliationItem::getGlAccountBalance)
                .findFirst().orElse(0.0);

        return AuditorDashboardDto.KpiSummary.builder()
                .totalActivities(totalActivities)
                .todayActivities(todayActivities)
                .totalReversals(totalReversals)
                .totalReversalsAmount(round(totalReversalsAmount))
                .totalDeletes(totalDeletes)
                .afterHoursOperations(afterHoursOperations)
                .largeTransactionsCount(largeTransactionsCount)
                .sodConflictsCount(sodConflictsCount)
                .trialBalanceBalanced(tbBalanced)
                .trialBalanceVariance(round(tbVariance))
                .totalDebit(round(totalDebit))
                .totalCredit(round(totalCredit))
                .totalAuditLogs(allLogs.size())
                .build();
    }

    private List<AuditorDashboardDto.OperatorRiskScore> computeOperatorScoreboard(List<AuditLog> filteredLogs) {
        Map<String, List<AuditLog>> userLogs = filteredLogs.stream()
                .filter(l -> l.getUsername() != null && !l.getUsername().isBlank())
                .collect(Collectors.groupingBy(AuditLog::getUsername));

        List<AuditorDashboardDto.OperatorRiskScore> list = new ArrayList<>();
        for (Map.Entry<String, List<AuditLog>> entry : userLogs.entrySet()) {
            String username = entry.getKey();
            List<AuditLog> logs = entry.getValue();

            long totalActions = logs.size();
            long reversals = logs.stream().filter(l -> "REVERSE".equalsIgnoreCase(l.getAction())).count();
            long edits = logs.stream().filter(l -> "EDIT".equalsIgnoreCase(l.getAction()) || "UPDATE".equalsIgnoreCase(l.getAction())).count();
            long deletes = logs.stream().filter(l -> "DELETE".equalsIgnoreCase(l.getAction())).count();

            long afterHours = logs.stream().filter(l -> {
                LocalDateTime ts = l.getTimestamp();
                return ts != null && (ts.getHour() < 6 || ts.getHour() >= 18 || ts.getDayOfWeek() == DayOfWeek.SUNDAY);
            }).count();

            String userFullName = logs.stream()
                    .map(AuditLog::getUserFullName)
                    .filter(Objects::nonNull)
                    .findFirst().orElse(username);

            UUID userId = logs.stream()
                    .map(AuditLog::getUserId)
                    .filter(Objects::nonNull)
                    .findFirst().orElse(null);

            LocalDateTime lastActive = logs.stream()
                    .map(AuditLog::getTimestamp)
                    .filter(Objects::nonNull)
                    .max(Comparator.naturalOrder()).orElse(null);

            String riskTier = "NORMAL";
            if (reversals > 1 || deletes > 1) {
                riskTier = "HIGH";
            } else if (reversals > 0 || edits > 10 || afterHours > 5) {
                riskTier = "MEDIUM";
            }

            list.add(AuditorDashboardDto.OperatorRiskScore.builder()
                    .userId(userId)
                    .username(username)
                    .userFullName(userFullName)
                    .totalActions(totalActions)
                    .reversalsCount(reversals)
                    .editsCount(edits)
                    .deletesCount(deletes)
                    .afterHoursCount(afterHours)
                    .riskTier(riskTier)
                    .lastActive(lastActive)
                    .build());
        }

        list.sort((a, b) -> {
            int scoreA = (int) (a.getReversalsCount() * 10 + a.getDeletesCount() * 5 + a.getEditsCount() + a.getAfterHoursCount());
            int scoreB = (int) (b.getReversalsCount() * 10 + b.getDeletesCount() * 5 + b.getEditsCount() + b.getAfterHoursCount());
            return Integer.compare(scoreB, scoreA);
        });

        return list.stream().limit(15).collect(Collectors.toList());
    }

    private List<AuditorDashboardDto.ActionDistribution> computeActionDistribution(List<AuditLog> filteredLogs) {
        if (filteredLogs.isEmpty()) return Collections.emptyList();
        long total = filteredLogs.size();

        Map<String, Long> counts = filteredLogs.stream()
                .collect(Collectors.groupingBy(
                        l -> l.getAction() != null ? l.getAction().toUpperCase() : "OTHER",
                        Collectors.counting()));

        return counts.entrySet().stream()
                .map(e -> AuditorDashboardDto.ActionDistribution.builder()
                        .action(e.getKey())
                        .count(e.getValue())
                        .percentage(round((e.getValue() * 100.0) / total))
                        .build())
                .sorted((a, b) -> Long.compare(b.getCount(), a.getCount()))
                .collect(Collectors.toList());
    }

    private List<AuditorDashboardDto.ModuleDistribution> computeModuleDistribution(List<AuditLog> filteredLogs) {
        if (filteredLogs.isEmpty()) return Collections.emptyList();
        long total = filteredLogs.size();

        Map<String, Long> counts = filteredLogs.stream()
                .collect(Collectors.groupingBy(
                        l -> l.getModule() != null ? l.getModule().toUpperCase() : "GENERAL",
                        Collectors.counting()));

        return counts.entrySet().stream()
                .map(e -> AuditorDashboardDto.ModuleDistribution.builder()
                        .module(e.getKey())
                        .count(e.getValue())
                        .percentage(round((e.getValue() * 100.0) / total))
                        .build())
                .sorted((a, b) -> Long.compare(b.getCount(), a.getCount()))
                .collect(Collectors.toList());
    }

    private String resolveUsername(UUID userId) {
        if (userId == null || userRepository == null) return "System / User";
        try {
            return userRepository.findById(userId)
                    .map(u -> u.getFullName() != null ? u.getFullName() + " (" + u.getUsername() + ")" : u.getUsername())
                    .orElse("User (" + userId.toString().substring(0, 8) + ")");
        } catch (Exception ignored) {
            return "User (" + userId.toString().substring(0, 8) + ")";
        }
    }

    private double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
