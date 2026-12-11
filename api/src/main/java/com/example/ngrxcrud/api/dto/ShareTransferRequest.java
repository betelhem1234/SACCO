package com.example.ngrxcrud.api.dto;

import java.util.List;
import java.util.UUID;

/**
 * Request body for a per-share-row transfer.
 * Each lineItem selects a source share_purchases row and how many units to transfer.
 */
public class ShareTransferRequest {
    private UUID sourceMemberId;
    private UUID destinationMemberId;
    private String ftp;
    private Long transferDate;
    private String remark;
    private List<LineItem> lineItems;

    public static class LineItem {
        private UUID sharePurchaseId;
        private Double unitsToTransfer;
        private Double amountToTransfer;

        public UUID getSharePurchaseId() { return sharePurchaseId; }
        public void setSharePurchaseId(UUID sharePurchaseId) { this.sharePurchaseId = sharePurchaseId; }
        public Double getUnitsToTransfer() { return unitsToTransfer; }
        public void setUnitsToTransfer(Double unitsToTransfer) { this.unitsToTransfer = unitsToTransfer; }
        public Double getAmountToTransfer() { return amountToTransfer; }
        public void setAmountToTransfer(Double amountToTransfer) { this.amountToTransfer = amountToTransfer; }
    }

    public UUID getSourceMemberId() { return sourceMemberId; }
    public void setSourceMemberId(UUID sourceMemberId) { this.sourceMemberId = sourceMemberId; }
    public UUID getDestinationMemberId() { return destinationMemberId; }
    public void setDestinationMemberId(UUID destinationMemberId) { this.destinationMemberId = destinationMemberId; }
    public String getFtp() { return ftp; }
    public void setFtp(String ftp) { this.ftp = ftp; }
    public Long getTransferDate() { return transferDate; }
    public void setTransferDate(Long transferDate) { this.transferDate = transferDate; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public List<LineItem> getLineItems() { return lineItems; }
    public void setLineItems(List<LineItem> lineItems) { this.lineItems = lineItems; }
}
