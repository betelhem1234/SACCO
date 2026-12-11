package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.dto.MemberExitRequestDto;
import com.example.ngrxcrud.api.model.MemberExitRequest;
import com.example.ngrxcrud.api.service.MemberExitService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.Map;

@RestController
@RequestMapping("/api/member-exits")
@RequiredArgsConstructor
public class MemberExitController {
    private final MemberExitService memberExitService;

    @GetMapping
    @PreAuthorize("hasAuthority('MEMBER_READ')")
    public List<MemberExitRequestDto> getAllRequests() {
        return memberExitService.getAllRequests();
    }

    @GetMapping("/calculate/{memberId}")
    @PreAuthorize("hasAuthority('MEMBER_READ')")
    public MemberExitRequestDto calculateExit(@PathVariable UUID memberId) {
        return memberExitService.calculateExit(memberId);
    }

    @PostMapping("/request")
    @PreAuthorize("hasAuthority('MEMBER_CREATE')")
    public MemberExitRequest requestExit(@RequestBody MemberExitRequestDto dto) {
        return memberExitService.requestExit(dto);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAuthority('MEMBER_UPDATE')")
    public MemberExitRequest approveExit(@PathVariable UUID id, @RequestBody Map<String, String> payload) {
        UUID approvedBy = UUID.fromString(payload.get("approvedBy"));
        return memberExitService.approveExit(id, approvedBy);
    }

    @PostMapping("/{id}/payout-savings")
    @PreAuthorize("hasAuthority('MEMBER_UPDATE')")
    public MemberExitRequest payoutSavings(@PathVariable UUID id, @RequestBody Map<String, String> payload) {
        String feeSource = payload.get("feeSource");
        String payoutMethod = payload.get("payoutMethod");
        UUID payoutBy = UUID.fromString(payload.get("payoutBy"));
        UUID feeBankAccountId = payload.get("feeBankAccountId") != null && !payload.get("feeBankAccountId").isEmpty() ? UUID.fromString(payload.get("feeBankAccountId")) : null;
        String feeTransactionReference = payload.get("feeTransactionReference");
        UUID deductFromSavingTypeId = payload.get("deductFromSavingTypeId") != null && !payload.get("deductFromSavingTypeId").isEmpty() ? UUID.fromString(payload.get("deductFromSavingTypeId")) : null;
        UUID payoutAccountId = payload.get("payoutAccountId") != null && !payload.get("payoutAccountId").isEmpty() ? UUID.fromString(payload.get("payoutAccountId")) : null;
        UUID payoutTransferMemberId = payload.get("payoutTransferMemberId") != null && !payload.get("payoutTransferMemberId").isEmpty() ? UUID.fromString(payload.get("payoutTransferMemberId")) : null;
        UUID payoutTransferSavingTypeId = payload.get("payoutTransferSavingTypeId") != null && !payload.get("payoutTransferSavingTypeId").isEmpty() ? UUID.fromString(payload.get("payoutTransferSavingTypeId")) : null;
        return memberExitService.payoutSavings(id, feeSource, payoutMethod, payoutBy, feeBankAccountId, feeTransactionReference, deductFromSavingTypeId, payoutAccountId, payoutTransferMemberId, payoutTransferSavingTypeId);
    }

    @PostMapping("/{id}/payout-shares")
    @PreAuthorize("hasAuthority('MEMBER_UPDATE')")
    public MemberExitRequest payoutShares(@PathVariable UUID id, @RequestBody Map<String, String> payload) {
        String payoutMethod = payload.get("payoutMethod");
        UUID payoutBy = UUID.fromString(payload.get("payoutBy"));
        UUID payoutAccountId = payload.get("payoutAccountId") != null && !payload.get("payoutAccountId").isEmpty() ? UUID.fromString(payload.get("payoutAccountId")) : null;
        UUID payoutTransferMemberId = payload.get("payoutTransferMemberId") != null && !payload.get("payoutTransferMemberId").isEmpty() ? UUID.fromString(payload.get("payoutTransferMemberId")) : null;
        UUID payoutTransferSavingTypeId = payload.get("payoutTransferSavingTypeId") != null && !payload.get("payoutTransferSavingTypeId").isEmpty() ? UUID.fromString(payload.get("payoutTransferSavingTypeId")) : null;
        return memberExitService.payoutShares(id, payoutMethod, payoutBy, payoutAccountId, payoutTransferMemberId, payoutTransferSavingTypeId);
    }
    @PostMapping("/{id}/reverse")
    @PreAuthorize("hasAuthority('MEMBER_UPDATE')")
    public MemberExitRequest reverseExit(@PathVariable UUID id) {
        return memberExitService.reverseExitStage(id, com.example.ngrxcrud.api.util.SecurityUtil.currentUserId());
    }
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('MEMBER_UPDATE')")
    public void deleteExit(@PathVariable UUID id) {
        memberExitService.deleteExitRequest(id);
    }

}
