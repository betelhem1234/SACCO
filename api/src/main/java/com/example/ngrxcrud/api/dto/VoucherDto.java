package com.example.ngrxcrud.api.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class VoucherDto {
    private String voucherNumber;
    private String voucherType; // CRV or CPV
    private Long date;
    private String memberName;
    private String memberId;
    private Double debitAmount;
    private Double creditAmount;
    private String amountInWords;
    private String description;
    private String paymentMode;
    private String referenceNo;
    private String preparedBy;
}
