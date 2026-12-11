package com.example.ngrxcrud.api.repository;

import com.example.ngrxcrud.api.model.SharePurchase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SharePurchaseRepository extends JpaRepository<SharePurchase, UUID> {
    List<SharePurchase> findAllByTransferId(UUID transferId);
    List<SharePurchase> findByMemberId(UUID memberId);
    List<SharePurchase> findByMemberIdAndStatus(UUID memberId, com.example.ngrxcrud.api.model.ShareStatus status);
    void deleteByFtp(String ftp);
}

