package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.dto.ApprovalLimitDto.*;
import com.example.ngrxcrud.api.service.ApprovalLimitService;
import com.example.ngrxcrud.api.util.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/approval-limits")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class ApprovalLimitController {

    private final ApprovalLimitService approvalLimitService;

    @GetMapping("/transaction-types")
    public List<TransactionTypeInfo> getTransactionTypes() {
        return approvalLimitService.getTransactionTypes();
    }

    @GetMapping("/my-limits")
    public List<EffectiveLimit> getMyLimits() {
        return approvalLimitService.getUserEffectiveLimits(SecurityUtil.currentUserId());
    }

    @GetMapping("/users/{userId}/effective")
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('MANAGER')")
    public List<EffectiveLimit> getUserEffectiveLimits(@PathVariable UUID userId) {
        return approvalLimitService.getUserEffectiveLimits(userId);
    }

    @GetMapping("/roles/{roleId}")
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('MANAGER')")
    public List<LimitItem> getRoleLimits(@PathVariable UUID roleId) {
        return approvalLimitService.getRoleLimits(roleId);
    }

    @RequestMapping(value = "/roles/{roleId}", method = {RequestMethod.POST, RequestMethod.PUT})
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<List<LimitItem>> setRoleLimits(@PathVariable UUID roleId, @RequestBody SetLimitsRequest request) {
        List<LimitItem> updated = approvalLimitService.setRoleLimits(roleId, request.getLimits());
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/users/{userId}")
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('MANAGER')")
    public List<EffectiveLimit> getUserLimits(@PathVariable UUID userId) {
        return approvalLimitService.getUserEffectiveLimits(userId);
    }

    @RequestMapping(value = "/users/{userId}", method = {RequestMethod.POST, RequestMethod.PUT})
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<List<EffectiveLimit>> setUserLimits(@PathVariable UUID userId, @RequestBody SetLimitsRequest request) {
        approvalLimitService.setUserLimits(userId, request.getLimits());
        return ResponseEntity.ok(approvalLimitService.getUserEffectiveLimits(userId));
    }

    @DeleteMapping("/users/{userId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Void> deleteUserLimits(@PathVariable UUID userId) {
        approvalLimitService.deleteUserLimits(userId);
        return ResponseEntity.noContent().build();
    }
}
