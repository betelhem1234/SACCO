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
@Table(name = "dividends")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Dividend {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "start_date", nullable = false)
    private Long startDate;

    @Column(name = "end_date", nullable = false)
    private Long endDate;

    @Column(name = "dividend_date")
    private Long dividendDate;

    @Column(name = "net_profit_amount", nullable = false)
    private Double netProfitAmount;

    @Column(name = "dividend_share_percentage")
    private Double dividendSharePercentage;

    @Column(name = "member_amount")
    private Double memberAmount;

    @Column(name = "reservation_amount")
    private Double reservationAmount;

    @Column(name = "additional_amount")
    private Double additionalAmount;

    @Column(name = "is_distributed")
    private Boolean isDistributed;

    @Column(name = "is_published")
    private Boolean isPublished;

    @Column(name = "remark")
    private String remark;

    @Column(name = "created_at", nullable = false)
    private Long createdAt;
}
