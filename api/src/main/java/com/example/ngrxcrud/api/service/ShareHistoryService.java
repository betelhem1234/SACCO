package com.example.ngrxcrud.api.service;

import com.example.ngrxcrud.api.model.ShareHistory;
import com.example.ngrxcrud.api.model.SharePurchase;
import com.example.ngrxcrud.api.repository.ShareHistoryRepository;
import com.example.ngrxcrud.api.repository.SharePurchaseRepository;
import com.example.ngrxcrud.api.repository.ShareTransferLineRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ShareHistoryService {

    private final ShareHistoryRepository shareHistoryRepository;
    private final SharePurchaseRepository sharePurchaseRepository;
    private final ShareTransferLineRepository shareTransferLineRepository;

    /** Opens a history row for a posted share purchase. Negative rows (exits/transfers) are skipped. */
    @Transactional
    public void createFor(SharePurchase purchase) {
        if (purchase.getUnits() == null || purchase.getUnits() <= 0) return;
        ShareHistory history = new ShareHistory();
        history.setTargetId(purchase.getId());
        history.setMemberId(purchase.getMemberId());
        history.setUnits(purchase.getUnits());
        history.setTotalAmount(purchase.getTotalAmount());
        history.setStartDate(purchase.getPurchaseDate() != null ? purchase.getPurchaseDate() : System.currentTimeMillis());
        history.setEndDate(null);
        history.setFtp(purchase.getFtp() != null ? purchase.getFtp() : purchase.getTransactionReference());
        shareHistoryRepository.save(history);
    }

    /**
     * Closes (fully or partially) the source holding's open history rows and opens
     * history for the destination purchase created from this transfer line.
     *
     * @return the number of units actually closed on the source side.
     */
    @Transactional
    public double applyTransferLine(UUID sourceMemberId, UUID sourcePurchaseId,
                                    UUID destPurchaseId, double unitsToTransfer,
                                    String ftp, long transferDate) {
        if (unitsToTransfer <= 0) return 0;

        List<ShareHistory> open = shareHistoryRepository
                .findByMemberIdAndTargetIdAndEndDateIsNullOrderByStartDateAsc(sourceMemberId, sourcePurchaseId);

        double remaining = unitsToTransfer;
        if (!open.isEmpty()) {
            for (ShareHistory row : open) {
                if (remaining <= 0) break;
                double rowUnits = row.getUnits() != null ? row.getUnits() : 0;
                if (rowUnits <= remaining + 0.0000001) {
                    remaining -= rowUnits;
                    row.setEndDate(transferDate);
                    shareHistoryRepository.save(row);
                } else {
                    // split: close the row, reopen the leftover as a new open row
                    double leftover = rowUnits - remaining;
                    row.setEndDate(transferDate);
                    shareHistoryRepository.save(row);

                    ShareHistory remainder = new ShareHistory();
                    remainder.setTargetId(sourcePurchaseId);
                    remainder.setMemberId(sourceMemberId);
                    remainder.setUnits(leftover);
                    remainder.setTotalAmount(round2(leftover * (row.getTotalAmount() / rowUnits)));
                    remainder.setStartDate(row.getStartDate());
                    remainder.setEndDate(null);
                    remainder.setFtp(row.getFtp());
                    shareHistoryRepository.save(remainder);
                    remaining = 0;
                }
            }
        }
        // Legacy purchases with no open history rows have nothing to close.

        SharePurchase dest = sharePurchaseRepository.findById(destPurchaseId).orElse(null);
        if (dest != null) {
            ShareHistory history = new ShareHistory();
            history.setTargetId(destPurchaseId);
            history.setMemberId(dest.getMemberId());
            history.setUnits(unitsToTransfer);
            history.setTotalAmount(dest.getTotalAmount());
            history.setStartDate(transferDate);
            history.setEndDate(null);
            history.setFtp(ftp);
            shareHistoryRepository.save(history);
        }

        return unitsToTransfer - remaining;
    }

    /** Reopens history rows closed for a set of source purchases at a given end date (transfer edit/delete). */
    @Transactional
    public void reopenForTargets(UUID memberId, List<UUID> targetIds, Long endDate) {
        if (targetIds == null || targetIds.isEmpty() || endDate == null) return;
        shareHistoryRepository.reopenForTargets(memberId, targetIds, endDate);
    }

    /** Full history rows for a member (active + closed). */
    public List<ShareHistory> historyForMember(UUID memberId) {
        return shareHistoryRepository.findByMemberId(memberId);
    }

    /** Removes history rows for a purchase when it is deleted or reversed. */
    @Transactional
    public void deleteForTarget(UUID targetId) {
        shareHistoryRepository.deleteByTargetId(targetId);
    }

    /** Units no longer transferable from a holding because they were moved by share transfers. */
    public double getRemainingUnits(UUID purchaseId) {
        SharePurchase purchase = sharePurchaseRepository.findById(purchaseId).orElse(null);
        if (purchase == null || purchase.getUnits() == null) return 0;
        double transferred = shareTransferLineRepository.findByPurchaseId(purchaseId).stream()
                .mapToDouble(l -> l.getUnits() != null ? l.getUnits() : 0)
                .sum();
        return Math.max(purchase.getUnits() - transferred, 0);
    }

    private double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}