package com.example.ngrxcrud.api.dto;

import com.example.ngrxcrud.api.model.ApprovalTransactionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public class ApprovalLimitDto {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LimitItem {
        private UUID id;
        private ApprovalTransactionType transactionType;
        private String transactionTypeName;
        private String transactionTypeDescription;
        private BigDecimal maxAmount;
        private Boolean isUnlimited;
        private String currency;
        private String notes;

        public boolean isUnlimited() {
            return Boolean.TRUE.equals(isUnlimited);
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EffectiveLimit {
        private ApprovalTransactionType transactionType;
        private String transactionTypeName;
        private String transactionTypeDescription;
        private BigDecimal maxAmount;
        private Boolean isUnlimited;
        private String source; // SUPER_ADMIN, USER_OVERRIDE, ROLE_DEFAULT, NONE

        public boolean isUnlimited() {
            return Boolean.TRUE.equals(isUnlimited);
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SetLimitsRequest {
        private List<LimitItem> limits;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TransactionTypeInfo {
        private String type;
        private String name;
        private String displayName;
        private String description;
        private String defaultCategory;
    }
}
