package com.example.ngrxcrud.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Table(name = "share_transfer_lines")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ShareTransferLine {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "transfer_id", nullable = false)
    private UUID transferId;

    @Column(name = "purchase_id", nullable = false)
    private UUID purchaseId;

    @Column(nullable = false)
    private Double units;

    @Column(name = "total_amount", nullable = false)
    private Double totalAmount;

    @Column
    private String remark;
}