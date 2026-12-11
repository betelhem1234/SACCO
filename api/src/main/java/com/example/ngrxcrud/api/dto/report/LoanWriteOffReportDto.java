package com.example.ngrxcrud.api.dto.report;
import java.math.BigDecimal;
import lombok.Data;

@Data
public class LoanWriteOffReportDto {
    private String loanId;
    private String memberName;
    private BigDecimal outstandingBalance;
    private BigDecimal amountRecovered;
    private BigDecimal amountWrittenOff;
    private String reason;
}
