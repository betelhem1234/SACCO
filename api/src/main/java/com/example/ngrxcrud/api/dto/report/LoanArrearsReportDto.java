package com.example.ngrxcrud.api.dto.report;
import java.math.BigDecimal;
import lombok.Data;

@Data
public class LoanArrearsReportDto {
    private String memberName;
    private String loanId;
    private BigDecimal outstandingPrincipal;
    private BigDecimal amountOverdue;
    private int daysOverdue;
    private String arrearsCategory;
    private String recoveryAction;
}
