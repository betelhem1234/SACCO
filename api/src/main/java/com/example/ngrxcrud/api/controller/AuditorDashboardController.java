package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.dto.AuditorDashboardDto;
import com.example.ngrxcrud.api.service.AuditorDashboardService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/auditor-dashboard")
public class AuditorDashboardController {

    @Autowired
    private AuditorDashboardService auditorDashboardService;

    @GetMapping("/summary")
    @PreAuthorize("hasRole('AUDITOR') or hasRole('SUPER_ADMIN') or hasRole('MANAGER')")
    public ResponseEntity<AuditorDashboardDto.DashboardResponse> getDashboardSummary(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        AuditorDashboardDto.DashboardResponse response = auditorDashboardService.getDashboardData(startDate, endDate);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/alerts")
    @PreAuthorize("hasRole('AUDITOR') or hasRole('SUPER_ADMIN') or hasRole('MANAGER')")
    public ResponseEntity<List<AuditorDashboardDto.RiskAlertItem>> getRiskAlerts(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        AuditorDashboardDto.DashboardResponse response = auditorDashboardService.getDashboardData(startDate, endDate);
        return ResponseEntity.ok(response.getRecentAlerts());
    }

    @GetMapping("/reconciliation")
    @PreAuthorize("hasRole('AUDITOR') or hasRole('SUPER_ADMIN') or hasRole('MANAGER')")
    public ResponseEntity<List<AuditorDashboardDto.ReconciliationItem>> getReconciliation() {
        AuditorDashboardDto.DashboardResponse response = auditorDashboardService.getDashboardData(null, null);
        return ResponseEntity.ok(response.getReconciliations());
    }

    @GetMapping("/operators")
    @PreAuthorize("hasRole('AUDITOR') or hasRole('SUPER_ADMIN') or hasRole('MANAGER')")
    public ResponseEntity<List<AuditorDashboardDto.OperatorRiskScore>> getTopOperators(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        AuditorDashboardDto.DashboardResponse response = auditorDashboardService.getDashboardData(startDate, endDate);
        return ResponseEntity.ok(response.getTopOperators());
    }
}
