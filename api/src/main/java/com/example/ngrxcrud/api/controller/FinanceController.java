package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.dto.FinanceReport;
import com.example.ngrxcrud.api.service.FinanceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/finance")
@CrossOrigin(origins = "*")
public class FinanceController {

    @Autowired
    private FinanceService financeService;

    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('ACCOUNT_READ') or hasAuthority('SAVING_READ')")
    public FinanceReport.SummaryReport summary(
            @RequestParam(required = false) Long from,
            @RequestParam(required = false) Long to) {
        return financeService.summary(from, to);
    }

    @GetMapping("/trial-balance")
    @PreAuthorize("hasAuthority('ACCOUNT_READ')")
    public FinanceReport.TrialBalanceReport trialBalance(
            @RequestParam(required = false) Long from,
            @RequestParam(required = false) Long to) {
        return financeService.trialBalance(from, to);
    }

    @GetMapping("/income-statement")
    @PreAuthorize("hasAuthority('ACCOUNT_READ')")
    public FinanceReport.IncomeStatementReport incomeStatement(
            @RequestParam(required = false) Long from,
            @RequestParam(required = false) Long to) {
        return financeService.incomeStatement(from, to);
    }

    @GetMapping("/balance-sheet")
    @PreAuthorize("hasAuthority('ACCOUNT_READ')")
    public FinanceReport.BalanceSheetReport balanceSheet(
            @RequestParam(required = false) Long from,
            @RequestParam(required = false) Long to) {
        return financeService.balanceSheet(from, to);
    }

    @GetMapping("/cash-flow")
    @PreAuthorize("hasAuthority('ACCOUNT_READ')")
    public FinanceReport.CashFlowReport cashFlow(
            @RequestParam(required = false) Long from,
            @RequestParam(required = false) Long to) {
        return financeService.cashFlow(from, to);
    }

    @GetMapping("/cash-flow-statement")
    @PreAuthorize("hasAuthority('ACCOUNT_READ')")
    public FinanceReport.CashFlowStatementReport cashFlowStatement(
            @RequestParam(required = false) Long from,
            @RequestParam(required = false) Long to) {
        return financeService.cashFlowStatement(from, to);
    }

    @GetMapping("/general-ledger")
    @PreAuthorize("hasAuthority('ACCOUNT_READ')")
    public FinanceReport.GeneralLedgerReport generalLedger(
            @RequestParam(required = false) Long from,
            @RequestParam(required = false) Long to,
            @RequestParam(required = false) UUID accountId) {
        return financeService.generalLedger(from, to, accountId);
    }

    @GetMapping("/retained-earnings")
    @PreAuthorize("hasAuthority('ACCOUNT_READ')")
    public FinanceReport.RetainedEarningsReport retainedEarnings(
            @RequestParam(required = false) Long from,
            @RequestParam(required = false) Long to) {
        return financeService.retainedEarnings(from, to);
    }

    @GetMapping("/statement-of-changes-in-equity")
    @PreAuthorize("hasAuthority('ACCOUNT_READ')")
    public FinanceReport.StatementOfChangesInEquityReport statementOfChangesInEquity(
            @RequestParam(required = false) Long from,
            @RequestParam(required = false) Long to) {
        return financeService.statementOfChangesInEquity(from, to);
    }

    @GetMapping("/monthly-report")
    @PreAuthorize("hasAuthority('ACCOUNT_READ')")
    public FinanceReport.MonthlyFinanceReport monthlyReport(@RequestParam int year) {
        return financeService.monthlyFinanceReport(year);
    }

    @GetMapping("/weekly-report")
    @PreAuthorize("hasAuthority('ACCOUNT_READ')")
    public FinanceReport.WeeklyFinanceReport weeklyReport(@RequestParam int year) {
        return financeService.weeklyFinanceReport(year);
    }

    @GetMapping("/period-detail")
    @PreAuthorize("hasAuthority('ACCOUNT_READ')")
    public FinanceReport.ReportDetail periodDetail(
            @RequestParam long from,
            @RequestParam long to,
            @RequestParam String category,
            @RequestParam(required = false) String accountName) {
        return financeService.periodDetail(from, to, category, accountName);
    }

    @GetMapping("/savings-report")
    @PreAuthorize("hasAuthority('SAVING_READ') or hasAuthority('ACCOUNT_READ')")
    public FinanceReport.SavingsReport savingsReport(
            @RequestParam(required = false) Long from,
            @RequestParam(required = false) Long to) {
        return financeService.savingsReport(from, to);
    }

    @GetMapping("/mandatory-tracker-report")
    @PreAuthorize("hasAuthority('SAVING_READ') or hasAuthority('ACCOUNT_READ')")
    public FinanceReport.MandatoryTrackerReport mandatoryTrackerReport(@RequestParam int year) {
        return financeService.mandatoryTrackerReport(year);
    }

    @GetMapping("/share-purchase-report")
    @PreAuthorize("hasAuthority('SHARE_READ') or hasAuthority('ACCOUNT_READ')")
    public FinanceReport.SharePurchaseReport sharePurchaseReport(
            @RequestParam(required = false) Long from,
            @RequestParam(required = false) Long to) {
        return financeService.sharePurchaseReport(from, to);
    }

    @GetMapping("/withdrawal-report")
    @PreAuthorize("hasAuthority('WITHDRAWAL_READ') or hasAuthority('ACCOUNT_READ')")
    public FinanceReport.WithdrawalReport withdrawalReport(
            @RequestParam(required = false) Long from,
            @RequestParam(required = false) Long to) {
        return financeService.withdrawalReport(from, to);
    }

    @GetMapping("/transfer-report")
    @PreAuthorize("hasAuthority('TRANSFER_READ') or hasAuthority('ACCOUNT_READ')")
    public FinanceReport.TransferReport transferReport(
            @RequestParam(required = false) Long from,
            @RequestParam(required = false) Long to) {
        return financeService.transferReport(from, to);
    }
}