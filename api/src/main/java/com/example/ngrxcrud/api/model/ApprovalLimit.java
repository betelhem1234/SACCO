package com.example.ngrxcrud.api.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "approval_limits", uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_tx_type", columnNames = {"user_id", "transaction_type"}),
        @UniqueConstraint(name = "uk_role_tx_type", columnNames = {"role_id", "transaction_type"})
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApprovalLimit {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "role_id")
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 50)
    private ApprovalTransactionType transactionType;

    @Column(name = "max_amount", precision = 18, scale = 2)
    private BigDecimal maxAmount;

    @Builder.Default
    @Column(name = "is_unlimited", nullable = false)
    private boolean isUnlimited = false;

    @Builder.Default
    @Column(name = "currency", length = 10)
    private String currency = "ETB";

    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
