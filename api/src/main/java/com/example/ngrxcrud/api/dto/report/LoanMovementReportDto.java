package com.example.ngrxcrud.api.dto.report;
import java.math.BigDecimal;
import lombok.Data;

@Data
public class LoanMovementReportDto {
    private String description;
    private BigDecimal amount;
    private int orderIndex;
}
