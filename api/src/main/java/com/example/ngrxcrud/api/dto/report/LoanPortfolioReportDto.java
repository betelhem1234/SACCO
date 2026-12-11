package com.example.ngrxcrud.api.dto.report;
import java.math.BigDecimal;
import lombok.Data;

@Data
public class LoanPortfolioReportDto {
    private String loanId;
    private String memberName;
    private String loanType;
    private BigDecimal disbursedAmount;
    private BigDecimal principalRepaid;
    private BigDecimal principalOutstanding;
    private BigDecimal interestOutstanding;
    private String status;
}
