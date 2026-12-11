package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.model.Saving;
import com.example.ngrxcrud.api.repository.SavingRepository;
import com.example.ngrxcrud.api.service.SavingService;
import com.example.ngrxcrud.api.util.SecurityUtil;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/savings")
@CrossOrigin(origins = "*")
public class SavingController {

    @Autowired
    private SavingRepository savingRepository;
    @Autowired
    private SavingService savingService;

    @GetMapping
    @PreAuthorize("hasAuthority('SAVING_READ')")
    public List<Saving> getAllSavings() {
        return savingRepository.findAll();
    }

    @GetMapping("/paged")
    @PreAuthorize("hasAuthority('SAVING_READ')")
    public Page<Saving> getSavingsPaged(
            @PageableDefault(size = 20, sort = "savingDate", direction = Sort.Direction.DESC) Pageable pageable) {
        return savingRepository.findAll(pageable);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('SAVING_CREATE')")
    public Saving addSaving(@RequestBody Saving saving) {
        return savingService.createSaving(saving, SecurityUtil.currentUserId());
    }

    /**
     * Approve a PENDING saving. The approver is the authenticated user;
     * the caller cannot choose who is recorded as the approver.
     */
    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAuthority('SAVING_APPROVE')")
    public Saving approveSaving(@PathVariable UUID id) {
        return savingService.approveSaving(id, SecurityUtil.currentUserId());
    }

    /**
     * Reject a PENDING saving. PENDING → REJECTED, no ledger posting.
     */
    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAuthority('SAVING_REJECT')")
    public Saving rejectSaving(@PathVariable UUID id) {
        return savingService.rejectSaving(id, SecurityUtil.currentUserId());
    }

    /**
     * Reverse a POSTED saving back to PENDING. Removes the ledger entries
     * and tracker contribution so the record can be corrected or rejected.
     */
    @PostMapping("/{id}/reverse")
    @PreAuthorize("hasAuthority('SAVING_UPDATE')")
    public Saving reverseSaving(@PathVariable UUID id) {
        return savingService.reverseSaving(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('SAVING_UPDATE')")
    public Saving updateSaving(@PathVariable UUID id, @RequestBody Saving incoming) {
        return savingService.updateSaving(id, incoming);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('SAVING_DELETE')")
    public void deleteSaving(@PathVariable UUID id) {
        savingService.deleteSaving(id);
    }

    /**
     * Returns the per-month mandatory saving tracker for a member.
     * Each row: { yearMonth, label, requiredAmount, paidAmount, remaining, status }.
     */
    @GetMapping("/{id}/tracker")
    @PreAuthorize("hasAuthority('SAVING_READ')")
    public List<Map<String, Object>> getTracker(@PathVariable UUID id) {
        return savingService.getTracker(id);
    }
}
