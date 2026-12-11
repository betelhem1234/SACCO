package com.example.ngrxcrud.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class AuditorDashboardDto {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KpiSummary {
        private long totalActivities;
        private long todayActivities;
        private long totalReversals;
        private double totalReversalsAmount;
        private long totalDeletes;
        private long afterHoursOperations;
        private long largeTransactionsCount;
        private long sodConflictsCount;
        private boolean trialBalanceBalanced;
        private double trialBalanceVariance;
        private double totalDebit;
        private double totalCredit;
        private long totalAuditLogs;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RiskAlertItem {
        private String id;
        private String title;
        private String description;
        private String severity; // CRITICAL, WARNING, INFO
        private String category; // REVERSAL, SOD_VIOLATION, AFTER_HOURS, LARGE_TRANSACTION, DELETION, SYSTEM_SECURITY
        private String username;
        private String userFullName;
        private String entityName;
        private String entityId;
        private Double amount;
        private LocalDateTime timestamp;
        private UUID auditLogId;
        private String status; // NEW, REVIEWED, FLAGGED
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReconciliationItem {
        private String controlName; // e.g. "Member Savings Deposits", "Loan Receivables", "Share Capital"
        private String glAccountCode; // e.g. "2101", "1201", "3101"
        private String glAccountName;
        private double subLedgerTotal;
        private double glAccountBalance;
        private double variance;
        private String status; // BALANCED, MISMATCH
        private String lastChecked;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OperatorRiskScore {
        private UUID userId;
        private String username;
        private String userFullName;
        private long totalActions;
        private long reversalsCount;
        private long editsCount;
        private long deletesCount;
        private long afterHoursCount;
        private String riskTier; // HIGH, MEDIUM, NORMAL
        private LocalDateTime lastActive;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActionDistribution {
        private String action;
        private long count;
        private double percentage;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ModuleDistribution {
        private String module;
        private long count;
        private double percentage;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DashboardResponse {
        private KpiSummary kpis;
        private List<RiskAlertItem> recentAlerts;
        private List<ReconciliationItem> reconciliations;
        private List<OperatorRiskScore> topOperators;
        private List<ActionDistribution> actionBreakdown;
        private List<ModuleDistribution> moduleBreakdown;
    }
}
