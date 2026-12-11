package com.example.ngrxcrud.api.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class ShareTransferableDto {
    private UUID id;
    private UUID memberId;
    private Long purchaseDate;
    private Double units;
    private Double totalAmount;
    private Double remainingUnits;
}