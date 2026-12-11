package com.example.ngrxcrud.api.dto.report;
import java.math.BigDecimal;
import lombok.Data;

@Data
public class LoanDisbursementReportDto {
    private String loanType;
    private int numberOfLoans;
    private BigDecimal amountApproved;
    private BigDecimal amountDisbursed;
}
