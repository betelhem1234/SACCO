package com.example.ngrxcrud.api.repository;

import com.example.ngrxcrud.api.model.Voucher;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface VoucherRepository extends JpaRepository<Voucher, UUID> {
    Optional<Voucher> findByTransactionId(UUID transactionId);
}
