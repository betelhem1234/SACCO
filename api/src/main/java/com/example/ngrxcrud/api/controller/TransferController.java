package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.model.Transfer;
import com.example.ngrxcrud.api.repository.TransferRepository;
import com.example.ngrxcrud.api.service.TransferService;
import com.example.ngrxcrud.api.util.SecurityUtil;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/transfers")
@CrossOrigin(origins = "*")
public class TransferController {

    @Autowired
    private TransferRepository transferRepository;
    @Autowired
    private TransferService transferService;

    @GetMapping
    @PreAuthorize("hasAuthority('TRANSFER_READ')")
    public List<Transfer> getAllTransfers() {
        return transferRepository.findAll();
    }

    @PostMapping
    @Transactional
    @PreAuthorize("hasAuthority('TRANSFER_CREATE')")
    public Transfer addTransfer(@RequestBody Transfer transfer) {
        return transferService.createTransfer(transfer, SecurityUtil.currentUserId());
    }

    @PutMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAuthority('TRANSFER_UPDATE')")
    public Transfer updateTransfer(@PathVariable UUID id, @RequestBody Transfer transfer) {
        return transferService.updateTransfer(id, transfer);
    }

    @DeleteMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAuthority('TRANSFER_DELETE')")
    public void deleteTransfer(@PathVariable UUID id) {
        transferService.deleteTransfer(id);
    }

    @PostMapping("/{id}/pay-fee")
    @Transactional
    @PreAuthorize("hasAuthority('TRANSFER_UPDATE')")
    public Transfer payFee(@PathVariable UUID id, @RequestBody(required = false) Map<String, String> body) {
        String reference = body != null ? body.get("feeReference") : null;
        return transferService.payTransferFee(id, SecurityUtil.currentUserId(), reference);
    }

    @PostMapping("/{id}/approve")
    @Transactional
    @PreAuthorize("hasAuthority('TRANSFER_APPROVE')")
    public Transfer approve(@PathVariable UUID id) {
        return transferService.approveTransfer(id, SecurityUtil.currentUserId());
    }

    @PostMapping("/{id}/execute")
    @Transactional
    @PreAuthorize("hasAuthority('TRANSFER_EXECUTE')")
    public Transfer execute(@PathVariable UUID id) {
        return transferService.executeTransfer(id, SecurityUtil.currentUserId());
    }

    @PostMapping("/{id}/reject")
    @Transactional
    @PreAuthorize("hasAuthority('TRANSFER_REJECT')")
    public Transfer reject(@PathVariable UUID id) {
        return transferService.rejectTransfer(id, SecurityUtil.currentUserId());
    }
}
