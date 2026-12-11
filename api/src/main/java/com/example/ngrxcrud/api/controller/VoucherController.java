package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.dto.VoucherDto;
import com.example.ngrxcrud.api.service.VoucherService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/vouchers")
@RequiredArgsConstructor
public class VoucherController {

    private final VoucherService voucherService;

    @GetMapping("/generate")
    public ResponseEntity<VoucherDto> generateVoucher(
            @RequestParam UUID transactionId,
            @RequestParam String type,
            Authentication authentication) {
        String currentUser = authentication != null ? authentication.getName() : "System";
        return ResponseEntity.ok(voucherService.generateVoucher(transactionId, type, currentUser));
    }
}
