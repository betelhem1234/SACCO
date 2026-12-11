package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.model.Withdrawal;
import com.example.ngrxcrud.api.repository.WithdrawalRepository;
import com.example.ngrxcrud.api.service.WithdrawalService;
import com.example.ngrxcrud.api.util.SecurityUtil;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/withdrawals")
@CrossOrigin(origins = "*")
public class WithdrawalController {

    @Autowired
    private WithdrawalRepository withdrawalRepository;
    @Autowired
    private WithdrawalService withdrawalService;

    @GetMapping
    @PreAuthorize("hasAuthority('WITHDRAWAL_READ')")
    public List<Withdrawal> getAllWithdrawals() {
        return withdrawalRepository.findAll();
    }

    @PostMapping
    @Transactional
    @PreAuthorize("hasAuthority('WITHDRAWAL_CREATE')")
    public Withdrawal addWithdrawal(@RequestBody Withdrawal withdrawal) {
        return withdrawalService.createWithdrawal(withdrawal, SecurityUtil.currentUserId());
    }

    @PostMapping("/{id}/approve")
    @Transactional
    @PreAuthorize("hasAuthority('WITHDRAWAL_APPROVE')")
    public Withdrawal approveWithdrawal(@PathVariable UUID id) {
        return withdrawalService.approveWithdrawal(id, SecurityUtil.currentUserId());
    }

    @PostMapping("/{id}/reject")
    @Transactional
    @PreAuthorize("hasAuthority('WITHDRAWAL_REJECT')")
    public Withdrawal rejectWithdrawal(@PathVariable UUID id) {
        return withdrawalService.rejectWithdrawal(id, SecurityUtil.currentUserId());
    }

    /**
     * Disburse an APPROVED withdrawal, posting it to the ledger.
     * Body: { "referenceNo": "REF-001" } — the disburser is the authenticated user.
     */
    @PostMapping("/{id}/disburse")
    @Transactional
    @PreAuthorize("hasAuthority('WITHDRAWAL_DISBURSE')")
    public Withdrawal disburseWithdrawal(@PathVariable UUID id,
                                         @RequestBody(required = false) Map<String, String> body) {
        String referenceNo = body != null ? body.getOrDefault("referenceNo", null) : null;
        return withdrawalService.disburseWithdrawal(id, SecurityUtil.currentUserId(), referenceNo);
    }

    @PutMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAuthority('WITHDRAWAL_UPDATE')")
    public Withdrawal updateWithdrawal(@PathVariable UUID id, @RequestBody Withdrawal withdrawal) {
        return withdrawalService.updateWithdrawal(id, withdrawal);
    }

    @DeleteMapping("/{id}")
    @Transactional
    @PreAuthorize("hasAuthority('WITHDRAWAL_DELETE')")
    public void deleteWithdrawal(@PathVariable UUID id) {
        withdrawalService.deleteWithdrawal(id);
    }
}
