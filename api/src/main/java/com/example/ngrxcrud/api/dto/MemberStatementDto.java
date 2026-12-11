package com.example.ngrxcrud.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MemberStatementDto {
    private MemberInfo member;
    private ShareSummary shares;
    private List<SavingAccountSummary> savings;
    private List<LoanAccountSummary> loans;
    private ConsolidationSummary consolidation;

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class MemberInfo {
        private String fullName;
        private String memberNumber;
        private String nationalId;
        private String joinDate;
        private String status;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ShareSummary {
        private List<ShareTransaction> transactions;
        private Double closingQuantity;
        private Double closingBalance;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ShareTransaction {
        private Long date;
        private String description;
        private String reference;
        private Double quantity;
        private Double price;
        private Double total;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class SavingAccountSummary {
        private UUID savingTypeId;
        private String savingTypeName;
        private Double monthlyContribution;
        private List<SavingTransaction> transactions;
        private Double closingBalance;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class SavingTransaction {
        private Long date;
        private String description;
        private String reference;
        private Double deposit;
        private Double withdrawal;
        private Double balance;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class LoanAccountSummary {
        private UUID loanId;
        private String loanName;
        private String status;
        private BigDecimal approvedAmount;
        private BigDecimal interestRate;
        private Integer termMonths;
        private BigDecimal installment;
        private List<LoanTransactionLine> transactions;
        private BigDecimal outstandingBalance;
        private String guarantorLiability;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class LoanTransactionLine {
        private Long date;
        private String description;
        private String reference;
        private BigDecimal principalPaid;
        private BigDecimal interestPaid;
        private BigDecimal loanBalance;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ConsolidationSummary {
        private Double totalAssets;
        private Double totalLiabilities;
        private Double netWorth;
    }
}
