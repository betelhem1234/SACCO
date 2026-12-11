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
@Table(name = "share_dividend")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ShareDividend {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "member_id", nullable = false)
    private UUID memberId;

    @Column(name = "claim_type", nullable = false)
    private Integer claimType;

    @Column(name = "dividend_id", nullable = false)
    private UUID dividendId;

    @Column(name = "target_id")
    private UUID targetId;

    @Column(name = "no_of_days")
    private Integer noOfDays;

    @Column(name = "is_full_year")
    private Boolean isFullYear;

    @Column(name = "weighted_average_share_amount")
    private Double weightedAverageShareAmount;

    @Column(name = "dividend_amount", nullable = false)
    private Double dividendAmount;

    @Column(name = "start_date")
    private Long startDate;

    @Column(name = "end_date")
    private Long endDate;

    @Column(name = "unit")
    private Double unit;
}
