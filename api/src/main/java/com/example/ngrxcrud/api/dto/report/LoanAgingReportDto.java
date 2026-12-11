package com.example.ngrxcrud.api.dto.report;
import java.math.BigDecimal;
import lombok.Data;

@Data
public class LoanAgingReportDto {
    private String agingCategory; // Current, 1-30, 31-60, 61-90, 91-180, Over 180
    private int numberOfLoans;
    private BigDecimal outstandingBalance;
    private double portfolioPercentage;
    private double provisionRate;
    private BigDecimal requiredProvision;
}
