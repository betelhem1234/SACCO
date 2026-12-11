package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.dto.MakerCheckerDto;
import com.example.ngrxcrud.api.service.MakerCheckerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/maker-checker")
@RequiredArgsConstructor
@CrossOrigin(origins = "*", maxAge = 3600)
public class MakerCheckerController {

    private final MakerCheckerService makerCheckerService;

    @GetMapping("/dashboard")
    @PreAuthorize("hasRole('AUDITOR') or hasRole('SUPER_ADMIN') or hasRole('MANAGER')")
    public ResponseEntity<MakerCheckerDto.DashboardResponse> getDashboard(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(required = false) String makerId,
            @RequestParam(required = false) String checkerId) {
        return ResponseEntity.ok(makerCheckerService.getDashboardData(startDate, endDate, makerId, checkerId));
    }
}
