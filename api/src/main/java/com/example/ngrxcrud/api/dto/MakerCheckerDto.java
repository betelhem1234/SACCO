package com.example.ngrxcrud.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

public class MakerCheckerDto {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DashboardResponse {
        private KpiSummary kpis;
        private List<UserProductivity> makerProductivity;
        private List<UserProductivity> checkerProductivity;
        private List<TransactionItem> transactions; // Unified list for pending AND processed
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class KpiSummary {
        private long totalPending;
        private long totalRequested;
        private long totalApproved;
        private long totalRejected;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserProductivity {
        private String userId;
        private String username;
        private String fullName;
        private long count; 
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TransactionItem {
        private String transactionId;
        private String module; 
        private String description;
        private double amount;
        private String makerId;
        private String makerName;
        private String checkerId;
        private String checkerName;
        private long requestedAt; 
        private Long actionAt; // when it was approved/rejected
        private String status; 
    }
}
