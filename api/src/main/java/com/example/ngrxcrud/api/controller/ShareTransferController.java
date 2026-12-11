package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.dto.ShareTransferRequest;
import com.example.ngrxcrud.api.model.*;
import com.example.ngrxcrud.api.repository.*;
import com.example.ngrxcrud.api.service.NotificationService;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/share-transfers")
@CrossOrigin(origins = "*")
public class ShareTransferController {

    @Autowired private ShareTransferRepository shareTransferRepository;
    @Autowired private SharePurchaseRepository sharePurchaseRepository;
    @Autowired private ShareHistoryRepository shareHistoryRepository;
    @Autowired private NotificationService notificationService;

    @GetMapping
    public List<ShareTransfer> getAll() {
        return shareTransferRepository.findAll();
    }

    /**
     * Create a new share transfer using per-share line items.
     * For each line item:
     *   - Partially or fully closes the source share_history row
     *   - Creates a negative share_purchases row for the source member
     *   - Creates a positive share_purchases row for the destination member
     *   - Creates a new open share_history row for the destination member
     */
    @PostMapping
    @Transactional
    public ShareTransfer create(@RequestBody ShareTransferRequest req) {
        if (req.getLineItems() == null || req.getLineItems().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one share line item is required.");
        }

        // Sum totals across all line items
        double totalUnits = req.getLineItems().stream().mapToDouble(l -> l.getUnitsToTransfer() != null ? l.getUnitsToTransfer() : 0.0).sum();
        double totalAmount = req.getLineItems().stream().mapToDouble(l -> l.getAmountToTransfer() != null ? l.getAmountToTransfer() : 0.0).sum();

        long transferDate = req.getTransferDate() != null ? req.getTransferDate() : System.currentTimeMillis();

        // Save header record
        ShareTransfer header = new ShareTransfer();
        header.setSourceMemberId(req.getSourceMemberId());
        header.setDestinationMemberId(req.getDestinationMemberId());
        header.setUnits(totalUnits);
        header.setTotalAmount(totalAmount);
        header.setTransferDate(transferDate);
        header.setFtp(req.getFtp());
        header.setRemark(req.getRemark());
        header.setCreatedAt(System.currentTimeMillis());
        ShareTransfer saved = shareTransferRepository.save(header);

        for (ShareTransferRequest.LineItem item : req.getLineItems()) {
            if (item.getUnitsToTransfer() == null || item.getUnitsToTransfer() <= 0) continue;

            SharePurchase source = sharePurchaseRepository.findById(item.getSharePurchaseId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Source share purchase not found: " + item.getSharePurchaseId()));

            double srcUnits = source.getUnits() != null ? source.getUnits() : 0.0;
            double srcAmount = source.getTotalAmount() != null ? source.getTotalAmount() : 0.0;
            double xferUnits = item.getUnitsToTransfer();
            double xferAmount = item.getAmountToTransfer() != null ? item.getAmountToTransfer() : (srcAmount * (xferUnits / srcUnits));

            if (xferUnits > srcUnits + 0.0001) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Cannot transfer more units (" + xferUnits + ") than available (" + srcUnits + ") for purchase " + source.getId());
            }

            // --- Close / split source share_history ---
            List<ShareHistory> srcHistory = shareHistoryRepository.findByTargetId(source.getId());
            for (ShareHistory h : srcHistory) {
                if (h.getEndDate() == null) {
                    h.setEndDate(transferDate);
                    shareHistoryRepository.save(h);

                    // If partially transferred, re-open for remaining units
                    double remaining = srcUnits - xferUnits;
                    if (remaining > 0.0001) {
                        ShareHistory remainder = new ShareHistory();
                        remainder.setTargetId(source.getId());
                        remainder.setMemberId(source.getMemberId());
                        remainder.setUnits(remaining);
                        remainder.setTotalAmount(srcAmount - xferAmount);
                        remainder.setStartDate(h.getStartDate());
                        remainder.setEndDate(null);
                        remainder.setFtp(source.getTransactionReference());
                        shareHistoryRepository.save(remainder);
                    }
                }
            }

            // --- Negative share_purchases row for source member ---
            SharePurchase negRow = new SharePurchase();
            negRow.setMemberId(req.getSourceMemberId());
            negRow.setUnits(-xferUnits);
            negRow.setTotalAmount(-xferAmount);
            negRow.setPurchaseDate(transferDate);
            negRow.setTransferId(saved.getId());  // link to transfer header, reusing transferId
            negRow.setTransactionReference(req.getFtp());
            negRow.setFtp(req.getFtp());
            negRow.setServiceFee(0.0);
            negRow.setRemark("Transfer out: " + (req.getRemark() != null ? req.getRemark() : ""));
            negRow.setCreatedAt(System.currentTimeMillis());
            negRow.setStatus(ShareStatus.POSTED);
            sharePurchaseRepository.save(negRow);

            // --- Positive share_purchases row for destination member ---
            SharePurchase posRow = new SharePurchase();
            posRow.setMemberId(req.getDestinationMemberId());
            posRow.setUnits(xferUnits);
            posRow.setTotalAmount(xferAmount);
            posRow.setPurchaseDate(transferDate);
            posRow.setTransferId(saved.getId());
            posRow.setTransactionReference(req.getFtp());
            posRow.setFtp(req.getFtp());
            posRow.setServiceFee(0.0);
            posRow.setRemark("Transfer in: " + (req.getRemark() != null ? req.getRemark() : ""));
            posRow.setCreatedAt(System.currentTimeMillis());
            posRow.setStatus(ShareStatus.POSTED);
            SharePurchase savedPos = sharePurchaseRepository.save(posRow);

            // --- Open share_history row for destination member ---
            ShareHistory destHistory = new ShareHistory();
            destHistory.setTargetId(savedPos.getId());
            destHistory.setMemberId(req.getDestinationMemberId());
            destHistory.setUnits(xferUnits);
            destHistory.setTotalAmount(xferAmount);
            destHistory.setStartDate(transferDate);
            destHistory.setEndDate(null);
            destHistory.setFtp(req.getFtp());
            shareHistoryRepository.save(destHistory);
        }

        notificationService.notifyApprovers("SHARE_APPROVE", "SHARE_TRANSFER_EXECUTED",
                "Share Transfer executed",
                "A share transfer of " + totalAmount + " ETB (" + totalUnits + " units) was executed.",
                "SHARE", saved.getId());

        return saved;
    }

    @DeleteMapping("/{id}")
    @Transactional
    public void delete(@PathVariable UUID id) {
        // Remove all share_purchases linked to this transfer (positive rows for dest, handled via ftp)
        List<SharePurchase> linked = sharePurchaseRepository.findAllByTransferId(id);
        for (SharePurchase p : linked) {
            // Remove history rows linked to positive destination rows
            shareHistoryRepository.deleteByTargetId(p.getId());
        }
        sharePurchaseRepository.deleteAll(linked);
        shareTransferRepository.deleteById(id);
    }
}
