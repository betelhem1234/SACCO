package com.example.ngrxcrud.api.dto.report;
import java.math.BigDecimal;
import lombok.Data;

@Data
public class LoanCollectionReportDto {
    private String loanType;
    private BigDecimal amountDue;
    private BigDecimal principalCollected;
    private BigDecimal interestCollected;
    private BigDecimal totalCollected;
    private double collectionRate;
}
