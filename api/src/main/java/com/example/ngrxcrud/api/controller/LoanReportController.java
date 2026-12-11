package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.dto.report.*;
import com.example.ngrxcrud.api.service.LoanReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/reports/loans")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class LoanReportController {

    @GetMapping("/write-offs")
    @PreAuthorize("hasAuthority('LOAN_READ')")
    public List<LoanWriteOffReportDto> getWriteOffs() { return new ArrayList<>(); }


    private final LoanReportService loanReportService;

    @GetMapping("/portfolio")
    @PreAuthorize("hasAuthority('LOAN_READ')")
    public List<LoanPortfolioReportDto> getPortfolio(
            @RequestParam(required = false) Long startDate,
            @RequestParam(required = false) Long endDate) {
        return loanReportService.getPortfolioReport(startDate, endDate);
    }

    @GetMapping("/disbursements")
    @PreAuthorize("hasAuthority('LOAN_READ')")
    public List<LoanDisbursementReportDto> getDisbursements(
            @RequestParam(required = false) Long startDate,
            @RequestParam(required = false) Long endDate) {
        return loanReportService.getDisbursementReport(startDate, endDate);
    }

    @GetMapping("/dashboard-kpi")
    @PreAuthorize("hasAuthority('LOAN_READ')")
    public LoanDashboardKpiDto getDashboardKpi(
            @RequestParam(required = false) Long startDate,
            @RequestParam(required = false) Long endDate) {
        return loanReportService.getDashboardKpi(startDate, endDate);
    }
    
    // Stub endpoints for the other reports
        @GetMapping("/collections")
    @PreAuthorize("hasAuthority('LOAN_READ')")
    public List<LoanCollectionReportDto> getCollections(
            @RequestParam(required = false) Long startDate,
            @RequestParam(required = false) Long endDate) {
        return loanReportService.getCollectionReport(startDate, endDate);
    }

        @GetMapping("/arrears")
    @PreAuthorize("hasAuthority('LOAN_READ')")
    public List<LoanArrearsReportDto> getArrears() {
        return loanReportService.getArrearsReport();
    }

    @GetMapping("/aging")
    @PreAuthorize("hasAuthority('LOAN_READ')")
    public List<LoanAgingReportDto> getAging() { return new ArrayList<>(); }

    @GetMapping("/product-performance")
    @PreAuthorize("hasAuthority('LOAN_READ')")
    public List<LoanTypeReportDto> getProductPerformance() { return new ArrayList<>(); }

    @GetMapping("/movement")
    @PreAuthorize("hasAuthority('LOAN_READ')")
    public List<LoanMovementReportDto> getMovement() { return new ArrayList<>(); }
}
