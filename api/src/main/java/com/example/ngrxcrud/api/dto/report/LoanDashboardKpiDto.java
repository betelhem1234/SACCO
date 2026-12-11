package com.example.ngrxcrud.api.dto.report;
import java.math.BigDecimal;
import lombok.Data;

@Data
public class LoanDashboardKpiDto {
    private int activeLoans;
    private BigDecimal totalPortfolio;
    private int newLoansDisbursed;
    private BigDecimal totalDisbursements;
    private BigDecimal principalCollected;
    private BigDecimal interestCollected;
    private BigDecimal totalArrears;
    private double portfolioAtRisk; // PAR %
    private BigDecimal loanLossProvision;
    private BigDecimal loansWrittenOff;
    private double collectionRate;
    private BigDecimal averageLoanSize;
}
