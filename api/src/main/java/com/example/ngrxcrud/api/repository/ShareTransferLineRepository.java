package com.example.ngrxcrud.api.repository;

import com.example.ngrxcrud.api.model.ShareTransferLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ShareTransferLineRepository extends JpaRepository<ShareTransferLine, UUID> {
    List<ShareTransferLine> findByTransferId(UUID transferId);
    List<ShareTransferLine> findByPurchaseId(UUID purchaseId);

    @Modifying
    @Query("DELETE FROM ShareTransferLine l WHERE l.transferId = :transferId")
    void deleteByTransferId(UUID transferId);
}