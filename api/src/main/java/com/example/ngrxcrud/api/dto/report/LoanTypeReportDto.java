package com.example.ngrxcrud.api.dto.report;
import java.math.BigDecimal;
import lombok.Data;

@Data
public class LoanTypeReportDto {
    private String loanType;
    private int noOutstanding;
    private BigDecimal totalOutstanding;
    private double portfolioPercentage;
    private BigDecimal arrearsAmount;
    private double arrearsPercentage;
}
