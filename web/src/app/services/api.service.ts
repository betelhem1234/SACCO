import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  Member, Saving, Account, SavingType, SavingTypeAmountHistory, Withdrawal, SharedLoanType, LoanRequest, Loan, LoanApprovalRequest, LoanSchedule, DisburseRequest, RepaymentRequest, DueAmountResponse, MemberSummaryPartialList, ShareSubscription, SharePurchase, ShareTransfer, ShareTransferable, MemberGroup, Transfer, AccountClassification,
  TrialBalanceReport, IncomeStatementReport, BalanceSheetReport, CashFlowReport, GeneralLedgerReport, RetainedEarningsReport, FinanceSummaryReport,
  MonthlyFinanceReport, WeeklyFinanceReport, StatementOfChangesInEquityReport, CashFlowStatementReport,
  ReportDetail, PeriodDetailParams, SavingsReport, MandatoryTrackerReport, SharePurchaseReport, WithdrawalReport, TransferReport,
  ExpenseRequest, FixedAsset, DepreciationEntry, AssetDisposal, RentalContract, RentalPayment,
  Dividend, ShareDividend, DividendDetail, DividendPreview, AppNotification,
} from '@sacco/shared-models';

@Injectable({
    providedIn: 'root'
})
export class ApiService {
    private http = inject(HttpClient);
    private apiUrl = '/sacco/api';

    // Members
    getMembers(): Observable<Member[]> {
        return this.http.get<Member[]>(`${this.apiUrl}/members`);
    }

    getMember(id: string): Observable<Member> {
        return this.http.get<Member>(`${this.apiUrl}/members/${id}`);
    }

    searchMembers(
        pageSize: number,
        pageIndex: number,
        sortField: string,
        sortDirection: string,
        searchText?: string,
        memberId?: string,
        memberType?: number,
        genderFilter?: number,
        branchId?: string,
        statusFilter?: number
    ): Observable<MemberSummaryPartialList> {
        let params = new HttpParams()
            .set('pageSize', String(pageSize))
            .set('pageIndex', String(pageIndex))
            .set('sortField', sortField)
            .set('sortDirection', sortDirection);
        if (searchText) params = params.set('searchText', searchText);
        if (memberId) params = params.set('memberId', memberId);
        if (memberType != null && memberType >= 0) params = params.set('memberType', String(memberType));
        if (genderFilter != null && genderFilter >= 0) params = params.set('genderFilter', String(genderFilter));
        if (branchId) params = params.set('branchId', branchId);
        if (statusFilter != null && statusFilter >= 0) params = params.set('statusFilter', String(statusFilter));
        return this.http.get<MemberSummaryPartialList>(`${this.apiUrl}/members/search`, { params });
    }

    addMember(member: Member): Observable<Member> {
        return this.http.post<Member>(`${this.apiUrl}/members`, member);
    }

    updateMember(id: string, member: Member): Observable<Member> {
        return this.http.put<Member>(`${this.apiUrl}/members/${id}`, member);
    }

    deleteMember(id: string): Observable<void> {
        return this.http.delete<void>(`${this.apiUrl}/members/${id}`);
    }

    memberDo(id: string, action: string, payload?: any): Observable<any> {
        return this.http.post(`${this.apiUrl}/members/${id}/${action}`, payload || {});
    }

    uploadExcel(file: FormData): Observable<any> {
        return this.http.post(`${this.apiUrl}/members/upload`, file);
    }

    uploadGroupExcel(file: FormData): Observable<any> {
        return this.http.post(`${this.apiUrl}/members/upload-group`, file);
    }

    downloadMembers(ids: string[]): Observable<any> {
        return this.http.post(`${this.apiUrl}/members/download`, { ids });
    }

    downloadAllMembers(): Observable<any> {
        return this.http.post(`${this.apiUrl}/members/download-all`, {});
    }

    emailConfirmation(id: string): Observable<any> {
        return this.http.post(`${this.apiUrl}/members/${id}/email-confirmation`, {});
    }

    // Member Groups
    getMemberGroups(memberId: string): Observable<MemberGroup[]> {
        return this.http.get<MemberGroup[]>(`${this.apiUrl}/member-groups/${memberId}`);
    }

    addMemberGroup(group: MemberGroup): Observable<MemberGroup> {
        return this.http.post<MemberGroup>(`${this.apiUrl}/member-groups`, group);
    }

    updateMemberGroup(id: string, group: MemberGroup): Observable<MemberGroup> {
        return this.http.put<MemberGroup>(`${this.apiUrl}/member-groups/${id}`, group);
    }

    deleteMemberGroup(id: string): Observable<void> {
        return this.http.delete<void>(`${this.apiUrl}/member-groups/${id}`);
    }

    // Branches
    getBranches(): Observable<any[]> {
        return this.http.get<any[]>(`${this.apiUrl}/branches`);
    }

    searchBranches(pageSize: number, pageIndex: number, sortField: string, sortDirection: string): Observable<any> {
        let params = new HttpParams()
            .set('pageSize', String(pageSize))
            .set('pageIndex', String(pageIndex))
            .set('sortField', sortField)
            .set('sortDirection', sortDirection);
        return this.http.get<any>(`${this.apiUrl}/branches`, { params });
    }

    // Regions / States
    getRegions(): Observable<any> {
        return this.http.get(`${this.apiUrl}/regions`);
    }

    addRegion(data: any): Observable<any> {
        return this.http.post(`${this.apiUrl}/regions`, data);
    }

    updateRegion(id: string, data: any): Observable<any> {
        return this.http.put(`${this.apiUrl}/regions/${id}`, data);
    }

    deleteRegion(id: string): Observable<any> {
        return this.http.delete(`${this.apiUrl}/regions/${id}`);
    }

    // Subcities
    getSubcities(): Observable<any> {
        return this.http.get(`${this.apiUrl}/subcities`);
    }

    getSubcitiesByRegion(regionId: string): Observable<any[]> {
        return this.http.get<any[]>(`${this.apiUrl}/subcities/region/${regionId}`);
    }

    addSubcity(data: any): Observable<any> {
        return this.http.post(`${this.apiUrl}/subcities`, data);
    }

    updateSubcity(id: string, data: any): Observable<any> {
        return this.http.put(`${this.apiUrl}/subcities/${id}`, data);
    }

    deleteSubcity(id: string): Observable<any> {
        return this.http.delete(`${this.apiUrl}/subcities/${id}`);
    }

    // Educations
    getEducations(): Observable<any[]> {
        return this.http.get<any[]>(`${this.apiUrl}/educations`);
    }

    addEducation(data: any): Observable<any> {
        return this.http.post(`${this.apiUrl}/educations`, data);
    }

    updateEducation(id: string, data: any): Observable<any> {
        return this.http.put(`${this.apiUrl}/educations/${id}`, data);
    }

    deleteEducation(id: string): Observable<any> {
        return this.http.delete(`${this.apiUrl}/educations/${id}`);
    }

    // Saving Types / Products
    getSavingTypes(): Observable<SavingType[]> {
        return this.http.get<SavingType[]>(`${this.apiUrl}/saving-types`);
    }

    addSavingType(savingType: SavingType): Observable<SavingType> {
        return this.http.post<SavingType>(`${this.apiUrl}/saving-types`, savingType);
    }

    updateSavingType(id: string, savingType: SavingType): Observable<SavingType> {
        return this.http.put<SavingType>(`${this.apiUrl}/saving-types/${id}`, savingType);
    }

    deleteSavingType(id: string): Observable<void> {
        return this.http.delete<void>(`${this.apiUrl}/saving-types/${id}`);
    }

    getSavingTypeHistory(id: string): Observable<SavingTypeAmountHistory[]> {
        return this.http.get<SavingTypeAmountHistory[]>(`${this.apiUrl}/saving-types/${id}/history`);
    }

    // Savings
    getSavings(): Observable<Saving[]> {
        return this.http.get<Saving[]>(`${this.apiUrl}/savings`);
    }

    getTracker(memberId: string): Observable<any[]> {
        return this.http.get<any[]>(`${this.apiUrl}/savings/${memberId}/tracker`);
    }

    addSaving(saving: Saving): Observable<Saving> {
        return this.http.post<Saving>(`${this.apiUrl}/savings`, saving);
    }

    updateSaving(id: string, saving: Saving): Observable<Saving> {
        return this.http.put<Saving>(`${this.apiUrl}/savings/${id}`, saving);
    }

    deleteSaving(id: string): Observable<void> {
        return this.http.delete<void>(`${this.apiUrl}/savings/${id}`);
    }

    approveSaving(id: string): Observable<Saving> {
        return this.http.post<Saving>(`${this.apiUrl}/savings/${id}/approve`, {});
    }

    rejectSaving(id: string): Observable<Saving> {
        return this.http.post<Saving>(`${this.apiUrl}/savings/${id}/reject`, {});
    }

    reverseSaving(id: string): Observable<Saving> {
        return this.http.post<Saving>(`${this.apiUrl}/savings/${id}/reverse`, {});
    }

    // Accounts
    getAccounts(accountType?: number, accountCategory?: number): Observable<Account[]> {
        let params = new HttpParams();
        if (accountType != null) params = params.set('accountType', String(accountType));
        if (accountCategory != null) params = params.set('accountCategory', String(accountCategory));
        return this.http.get<Account[]>(`${this.apiUrl}/accounts`, { params });
    }

    addAccount(account: Account): Observable<Account> {
        return this.http.post<Account>(`${this.apiUrl}/accounts`, account);
    }

    updateAccount(id: string, account: Account): Observable<Account> {
        return this.http.put<Account>(`${this.apiUrl}/accounts/${id}`, account);
    }

    deleteAccount(id: string): Observable<void> {
        return this.http.delete<void>(`${this.apiUrl}/accounts/${id}`);
    }

    // Withdrawals
    getWithdrawals(): Observable<Withdrawal[]> {
        return this.http.get<Withdrawal[]>(`${this.apiUrl}/withdrawals`);
    }

    addWithdrawal(withdrawal: Withdrawal): Observable<Withdrawal> {
        return this.http.post<Withdrawal>(`${this.apiUrl}/withdrawals`, withdrawal);
    }

    updateWithdrawal(id: string, withdrawal: Withdrawal): Observable<Withdrawal> {
        return this.http.put<Withdrawal>(`${this.apiUrl}/withdrawals/${id}`, withdrawal);
    }

    deleteWithdrawal(id: string): Observable<void> {
        return this.http.delete<void>(`${this.apiUrl}/withdrawals/${id}`);
    }

    approveWithdrawal(id: string, approvedBy?: string): Observable<Withdrawal> {
        return this.http.post<Withdrawal>(`${this.apiUrl}/withdrawals/${id}/approve`, { approvedBy });
    }

    rejectWithdrawal(id: string): Observable<Withdrawal> {
        return this.http.post<Withdrawal>(`${this.apiUrl}/withdrawals/${id}/reject`, {});
    }

    disburseWithdrawal(id: string, payload?: { disbursedBy?: string; referenceNo?: string }): Observable<Withdrawal> {
        return this.http.post<Withdrawal>(`${this.apiUrl}/withdrawals/${id}/disburse`, payload || {});
    }

    // Loan Types
    getLoanTypes(): Observable<SharedLoanType[]> {
        return this.http.get<SharedLoanType[]>(`${this.apiUrl}/loan-types`);
    }

    addLoanType(loanType: SharedLoanType): Observable<SharedLoanType> {
        return this.http.post<SharedLoanType>(`${this.apiUrl}/loan-types`, loanType);
    }

    updateLoanType(id: string, loanType: SharedLoanType): Observable<SharedLoanType> {
        return this.http.put<SharedLoanType>(`${this.apiUrl}/loan-types/${id}`, loanType);
    }

    deleteLoanType(id: string): Observable<void> {
        return this.http.delete<void>(`${this.apiUrl}/loan-types/${id}`);
    }

    // Loan Requests
    getLoanRequests(): Observable<LoanRequest[]> {
        return this.http.get<LoanRequest[]>(`${this.apiUrl}/loans/requests`);
    }

    submitLoanRequest(request: LoanRequest): Observable<LoanRequest> {
        return this.http.post<LoanRequest>(`${this.apiUrl}/loans/request`, request);
    }

    verifyLoanDocs(requestId: string, note?: string): Observable<LoanRequest> {
        return this.http.post<LoanRequest>(`${this.apiUrl}/loans/requests/${requestId}/verify-docs`, { note });
    }

    auditLoanReview(requestId: string, note?: string): Observable<LoanRequest> {
        return this.http.post<LoanRequest>(`${this.apiUrl}/loans/requests/${requestId}/audit-review`, { note });
    }

    rejectLoanRequest(requestId: string): Observable<LoanRequest> {
        return this.http.post<LoanRequest>(`${this.apiUrl}/loans/reject/${requestId}`, {});
    }

    approveLoanRequest(requestId: string, payload?: LoanApprovalRequest | { approvedBy?: string }): Observable<Loan> {
        return this.http.post<Loan>(`${this.apiUrl}/loans/approve/${requestId}`, payload || {});
    }

    reverseLoanRequestStage(requestId: string, reason?: string): Observable<LoanRequest> {
        return this.http.post<LoanRequest>(`${this.apiUrl}/loans/requests/${requestId}/reverse`, { reason });
    }

    reverseLoanApproval(requestId: string, reason?: string): Observable<LoanRequest> {
        return this.http.post<LoanRequest>(`${this.apiUrl}/loans/requests/${requestId}/reverse-approval`, { reason });
    }

    reverseAuditReview(requestId: string, reason?: string): Observable<LoanRequest> {
        return this.http.post<LoanRequest>(`${this.apiUrl}/loans/requests/${requestId}/reverse-audit`, { reason });
    }

    reverseDocVerification(requestId: string, reason?: string): Observable<LoanRequest> {
        return this.http.post<LoanRequest>(`${this.apiUrl}/loans/requests/${requestId}/reverse-verification`, { reason });
    }

    reverseLoanRejection(requestId: string, reason?: string): Observable<LoanRequest> {
        return this.http.post<LoanRequest>(`${this.apiUrl}/loans/requests/${requestId}/reverse-rejection`, { reason });
    }


    // Loan Reports
    getLoanPortfolioReport(params?: any): Observable<any[]> {
        return this.http.get<any[]>(`${this.apiUrl}/reports/loans/portfolio`, { params });
    }
    getLoanDisbursementReport(params?: any): Observable<any[]> {
        return this.http.get<any[]>(`${this.apiUrl}/reports/loans/disbursements`, { params });
    }
    getLoanDashboardKpi(params?: any): Observable<any> {
        return this.http.get<any>(`${this.apiUrl}/reports/loans/dashboard-kpi`, { params });
    }
    getLoanCollectionReport(params?: any): Observable<any[]> {
        return this.http.get<any[]>(`${this.apiUrl}/reports/loans/collections`, { params });
    }
    getLoanArrearsReport(params?: any): Observable<any[]> {
        return this.http.get<any[]>(`${this.apiUrl}/reports/loans/arrears`, { params });
    }
    getLoanAgingReport(params?: any): Observable<any[]> {
        return this.http.get<any[]>(`${this.apiUrl}/reports/loans/aging`, { params });
    }
    getLoanProductPerformanceReport(params?: any): Observable<any[]> {
        return this.http.get<any[]>(`${this.apiUrl}/reports/loans/product-performance`, { params });
    }
    getLoanWriteOffReport(params?: any): Observable<any[]> {
        return this.http.get<any[]>(`${this.apiUrl}/reports/loans/write-offs`, { params });
    }
    getLoanMovementReport(params?: any): Observable<any[]> {
        return this.http.get<any[]>(`${this.apiUrl}/reports/loans/movement`, { params });
    }
    // Loans
    getLoans(): Observable<Loan[]> {
        return this.http.get<Loan[]>(`${this.apiUrl}/loans`);
    }

    disburseLoan(loanId: string, payload: DisburseRequest): Observable<Loan> {
        return this.http.post<Loan>(`${this.apiUrl}/loans/disburse/${loanId}`, payload);
    }

    reverseDisbursement(loanId: string, reason?: string): Observable<Loan> {
        return this.http.post<Loan>(`${this.apiUrl}/loans/disburse/${loanId}/reverse`, { reason });
    }

    repayLoan(loanId: string, payload: RepaymentRequest): Observable<Loan> {
        return this.http.post<Loan>(`${this.apiUrl}/loans/repay/${loanId}`, payload);
    }

    getLoanSchedule(loanId: string): Observable<LoanSchedule[]> {
        return this.http.get<LoanSchedule[]>(`${this.apiUrl}/loans/${loanId}/schedule`);
    }

    getLoanDue(loanId: string): Observable<DueAmountResponse> {
        return this.http.get<DueAmountResponse>(`${this.apiUrl}/loans/${loanId}/due`);
    }

    recalculateLoanPenalty(loanId: string, referenceDate?: number): Observable<LoanSchedule[]> {
        return this.http.post<LoanSchedule[]>(`${this.apiUrl}/loans/${loanId}/recalculate-penalty`, referenceDate ? { referenceDate } : {});
    }

    updateSchedulePenalty(scheduleId: string, penaltyAmount: number, interestOfInterestAmount: number): Observable<LoanSchedule> {
        return this.http.put<LoanSchedule>(`${this.apiUrl}/loans/schedules/${scheduleId}/penalty`, { penaltyAmount, interestOfInterestAmount });
    }

    // Share Subscriptions
    getShareSubscriptions(): Observable<ShareSubscription[]> {
        return this.http.get<ShareSubscription[]>(`${this.apiUrl}/shares/subscriptions`);
    }

    addShareSubscription(sub: ShareSubscription): Observable<ShareSubscription> {
        return this.http.post<ShareSubscription>(`${this.apiUrl}/shares/subscriptions`, sub);
    }

    updateShareSubscription(id: string, sub: ShareSubscription): Observable<ShareSubscription> {
        return this.http.put<ShareSubscription>(`${this.apiUrl}/shares/subscriptions/${id}`, sub);
    }

    deleteShareSubscription(id: string): Observable<void> {
        return this.http.delete<void>(`${this.apiUrl}/shares/subscriptions/${id}`);
    }

    approveShareSubscription(id: string, approvedBy?: string): Observable<ShareSubscription> {
        return this.http.post<ShareSubscription>(`${this.apiUrl}/shares/subscriptions/${id}/approve`, { approvedBy });
    }

    rejectShareSubscription(id: string): Observable<ShareSubscription> {
        return this.http.post<ShareSubscription>(`${this.apiUrl}/shares/subscriptions/${id}/reject`, {});
    }

    reverseShareSubscription(id: string): Observable<ShareSubscription> {
        return this.http.post<ShareSubscription>(`${this.apiUrl}/shares/subscriptions/${id}/reverse`, {});
    }

    // Share Purchases
    getSharePurchases(): Observable<SharePurchase[]> {
        return this.http.get<SharePurchase[]>(`${this.apiUrl}/shares/purchases`);
    }

    addSharePurchase(purchase: SharePurchase): Observable<SharePurchase> {
        return this.http.post<SharePurchase>(`${this.apiUrl}/shares/purchases`, purchase);
    }

    updateSharePurchase(id: string, purchase: SharePurchase): Observable<SharePurchase> {
        return this.http.put<SharePurchase>(`${this.apiUrl}/shares/purchases/${id}`, purchase);
    }

    deleteSharePurchase(id: string): Observable<void> {
        return this.http.delete<void>(`${this.apiUrl}/shares/purchases/${id}`);
    }

    approveSharePurchase(id: string, approvedBy?: string): Observable<SharePurchase> {
        return this.http.post<SharePurchase>(`${this.apiUrl}/shares/purchases/${id}/approve`, { approvedBy });
    }

    rejectSharePurchase(id: string): Observable<SharePurchase> {
        return this.http.post<SharePurchase>(`${this.apiUrl}/shares/purchases/${id}/reject`, {});
    }

    reverseSharePurchase(id: string): Observable<SharePurchase> {
        return this.http.post<SharePurchase>(`${this.apiUrl}/shares/purchases/${id}/reverse`, {});
    }

    // Transfers
    getTransfers(): Observable<Transfer[]> {
        return this.http.get<Transfer[]>(`${this.apiUrl}/transfers`);
    }

    addTransfer(transfer: Transfer): Observable<Transfer> {
        return this.http.post<Transfer>(`${this.apiUrl}/transfers`, transfer);
    }

    updateTransfer(id: string, transfer: Transfer): Observable<Transfer> {
        return this.http.put<Transfer>(`${this.apiUrl}/transfers/${id}`, transfer);
    }

    deleteTransfer(id: string): Observable<void> {
        return this.http.delete<void>(`${this.apiUrl}/transfers/${id}`);
    }

    approveTransfer(id: string, approvedBy?: string): Observable<Transfer> {
        return this.http.post<Transfer>(`${this.apiUrl}/transfers/${id}/approve`, { approvedBy });
    }

    rejectTransfer(id: string): Observable<Transfer> {
        return this.http.post<Transfer>(`${this.apiUrl}/transfers/${id}/reject`, {});
    }

    executeTransfer(id: string, executedBy?: string): Observable<Transfer> {
        return this.http.post<Transfer>(`${this.apiUrl}/transfers/${id}/execute`, { executedBy });
    }

    payTransferFee(id: string, payload?: { feePaidBy?: string; feeReference?: string }): Observable<Transfer> {
        return this.http.post<Transfer>(`${this.apiUrl}/transfers/${id}/pay-fee`, payload || {});
    }

    // Share Transfers
    getShareTransfers(): Observable<ShareTransfer[]> {
        return this.http.get<ShareTransfer[]>(`${this.apiUrl}/share-transfers`);
    }

    getSharesByMember(memberId: string): Observable<any[]> {
        return this.http.get<any[]>(`${this.apiUrl}/shares/purchases/member/${memberId}`);
    }

    addShareTransfer(transfer: any): Observable<ShareTransfer> {
        return this.http.post<ShareTransfer>(`${this.apiUrl}/share-transfers`, transfer);
    }

    deleteShareTransfer(id: string): Observable<void> {
        return this.http.delete<void>(`${this.apiUrl}/share-transfers/${id}`);
    }

    // Settings
    getSettings(): Observable<Record<string, string>> {
        return this.http.get<Record<string, string>>(`${this.apiUrl}/settings`);
    }

    updateSettings(settings: Record<string, string>): Observable<Record<string, string>> {
        return this.http.put<Record<string, string>>(`${this.apiUrl}/settings`, settings);
    }

    // Dividends
    getDividends(): Observable<Dividend[]> {
        return this.http.get<Dividend[]>(`${this.apiUrl}/dividends`);
    }

    getDividend(id: string): Observable<DividendDetail> {
        return this.http.get<DividendDetail>(`${this.apiUrl}/dividends/${id}`);
    }

    previewDividend(startDate: number, endDate: number): Observable<DividendPreview> {
        return this.http.post<DividendPreview>(`${this.apiUrl}/dividends/preview`, { startDate, endDate });
    }

    generateDividend(payload: { startDate: number; endDate: number; dividendDate?: number; remark?: string }): Observable<Dividend> {
        return this.http.post<Dividend>(`${this.apiUrl}/dividends/generate`, payload);
    }

    publishDividend(id: string): Observable<Dividend> {
        return this.http.post<Dividend>(`${this.apiUrl}/dividends/${id}/publish`, {});
    }

    deleteDividend(id: string): Observable<void> {
        return this.http.delete<void>(`${this.apiUrl}/dividends/${id}`);
    }

    // ─── Finance reports ────────────────────────────────────────────────────

    private financeParams(from?: number | null, to?: number | null, accountId?: string): HttpParams {
        let params = new HttpParams();
        if (from != null) params = params.set('from', String(from));
        if (to != null) params = params.set('to', String(to));
        if (accountId) params = params.set('accountId', accountId);
        return params;
    }

    getTrialBalance(from?: number | null, to?: number | null): Observable<TrialBalanceReport> {
        return this.http.get<TrialBalanceReport>(`${this.apiUrl}/finance/trial-balance`, { params: this.financeParams(from, to) });
    }

    getIncomeStatement(from?: number | null, to?: number | null): Observable<IncomeStatementReport> {
        return this.http.get<IncomeStatementReport>(`${this.apiUrl}/finance/income-statement`, { params: this.financeParams(from, to) });
    }

    getBalanceSheet(from?: number | null, to?: number | null): Observable<BalanceSheetReport> {
        return this.http.get<BalanceSheetReport>(`${this.apiUrl}/finance/balance-sheet`, { params: this.financeParams(from, to) });
    }

    getCashFlow(from?: number | null, to?: number | null): Observable<CashFlowReport> {
        return this.http.get<CashFlowReport>(`${this.apiUrl}/finance/cash-flow`, { params: this.financeParams(from, to) });
    }

    getCashFlowStatement(from?: number | null, to?: number | null): Observable<CashFlowStatementReport> {
        return this.http.get<CashFlowStatementReport>(`${this.apiUrl}/finance/cash-flow-statement`, { params: this.financeParams(from, to) });
    }

    getGeneralLedger(from?: number | null, to?: number | null, accountId?: string): Observable<GeneralLedgerReport> {
        return this.http.get<GeneralLedgerReport>(`${this.apiUrl}/finance/general-ledger`, { params: this.financeParams(from, to, accountId) });
    }

    getRetainedEarnings(from?: number | null, to?: number | null): Observable<RetainedEarningsReport> {
        return this.http.get<RetainedEarningsReport>(`${this.apiUrl}/finance/retained-earnings`, { params: this.financeParams(from, to) });
    }

    getStatementOfChangesInEquity(from?: number | null, to?: number | null): Observable<StatementOfChangesInEquityReport> {
        return this.http.get<StatementOfChangesInEquityReport>(`${this.apiUrl}/finance/statement-of-changes-in-equity`, { params: this.financeParams(from, to) });
    }

    getFinanceSummary(from?: number | null, to?: number | null): Observable<FinanceSummaryReport> {
        return this.http.get<FinanceSummaryReport>(`${this.apiUrl}/finance/summary`, { params: this.financeParams(from, to) });
    }

    getDueAmount(loanId: string, date?: string): Observable<DueAmountResponse> {
        let params = new HttpParams();
        if (date) params = params.set('date', date);
        return this.http.get<DueAmountResponse>(`${this.apiUrl}/loans/${loanId}/due-amount`, { params });
    }

    getLoanTransactions(loanId: string): Observable<any[]> {
        return this.http.get<any[]>(`${this.apiUrl}/loans/${loanId}/transactions`);
    }

    getMonthlyReport(year: number): Observable<MonthlyFinanceReport> {
        let params = new HttpParams().set('year', String(year));
        return this.http.get<MonthlyFinanceReport>(`${this.apiUrl}/finance/monthly-report`, { params });
    }

    getWeeklyReport(year: number): Observable<WeeklyFinanceReport> {
        let params = new HttpParams().set('year', String(year));
        return this.http.get<WeeklyFinanceReport>(`${this.apiUrl}/finance/weekly-report`, { params });
    }

    getPeriodDetail(params: PeriodDetailParams): Observable<ReportDetail> {
        let p = new HttpParams()
            .set('from', String(params.from))
            .set('to', String(params.to))
            .set('category', params.category);
        if (params.accountName) {
            p = p.set('accountName', params.accountName);
        }
        return this.http.get<ReportDetail>(`${this.apiUrl}/finance/period-detail`, { params: p });
    }

    getSavingsReport(from?: number | null, to?: number | null): Observable<SavingsReport> {
        return this.http.get<SavingsReport>(`${this.apiUrl}/finance/savings-report`, { params: this.financeParams(from, to) });
    }

    getMandatoryTrackerReport(year: number): Observable<MandatoryTrackerReport> {
        let params = new HttpParams().set('year', String(year));
        return this.http.get<MandatoryTrackerReport>(`${this.apiUrl}/finance/mandatory-tracker-report`, { params });
    }

    getSharePurchaseReport(from?: number | null, to?: number | null): Observable<SharePurchaseReport> {
        return this.http.get<SharePurchaseReport>(`${this.apiUrl}/finance/share-purchase-report`, { params: this.financeParams(from, to) });
    }

    getWithdrawalReport(from?: number | null, to?: number | null): Observable<WithdrawalReport> {
        return this.http.get<WithdrawalReport>(`${this.apiUrl}/finance/withdrawal-report`, { params: this.financeParams(from, to) });
    }

    getTransferReport(from?: number | null, to?: number | null): Observable<TransferReport> {
        return this.http.get<TransferReport>(`${this.apiUrl}/finance/transfer-report`, { params: this.financeParams(from, to) });
    }

    // Account Classifications
    getAccountClassifications(): Observable<AccountClassification[]> {
        return this.http.get<AccountClassification[]>(`${this.apiUrl}/account-classifications`);
    }

    addAccountClassification(accountClassification: AccountClassification): Observable<AccountClassification> {
        return this.http.post<AccountClassification>(`${this.apiUrl}/account-classifications`, accountClassification);
    }

    updateAccountClassification(id: string, accountClassification: AccountClassification): Observable<AccountClassification> {
        return this.http.put<AccountClassification>(`${this.apiUrl}/account-classifications/${id}`, accountClassification);
    }

    deleteAccountClassification(id: string): Observable<void> {
        return this.http.delete<void>(`${this.apiUrl}/account-classifications/${id}`);
    }

    // Assets & Expenses
    getExpenseRequests(): Observable<ExpenseRequest[]> {
        return this.http.get<ExpenseRequest[]>(`${this.apiUrl}/assets-expenses/requests`);
    }

    createExpenseRequest(request: ExpenseRequest): Observable<ExpenseRequest> {
        return this.http.post<ExpenseRequest>(`${this.apiUrl}/assets-expenses/requests`, request);
    }

    updateExpenseRequest(id: string, request: ExpenseRequest): Observable<ExpenseRequest> {
        return this.http.put<ExpenseRequest>(`${this.apiUrl}/assets-expenses/requests/${id}`, request);
    }

    deleteExpenseRequest(id: string): Observable<void> {
        return this.http.delete<void>(`${this.apiUrl}/assets-expenses/requests/${id}`);
    }

    approveExpenseRequest(id: string, approvedBy?: string): Observable<ExpenseRequest> {
        return this.http.post<ExpenseRequest>(`${this.apiUrl}/assets-expenses/requests/${id}/approve`, { approvedBy });
    }

    rejectExpenseRequest(id: string): Observable<ExpenseRequest> {
        return this.http.post<ExpenseRequest>(`${this.apiUrl}/assets-expenses/requests/${id}/reject`, {});
    }

    payExpenseRequest(id: string, paymentAccountId?: string, paidDate?: number): Observable<ExpenseRequest> {
        return this.http.post<ExpenseRequest>(`${this.apiUrl}/assets-expenses/requests/${id}/pay`, { paymentAccountId, paidDate });
    }

    getFixedAssets(): Observable<FixedAsset[]> {
        return this.http.get<FixedAsset[]>(`${this.apiUrl}/assets-expenses/assets`);
    }

    addFixedAsset(asset: FixedAsset): Observable<FixedAsset> {
        return this.http.post<FixedAsset>(`${this.apiUrl}/assets-expenses/assets`, asset);
    }

    updateFixedAsset(id: string, asset: FixedAsset): Observable<FixedAsset> {
        return this.http.put<FixedAsset>(`${this.apiUrl}/assets-expenses/assets/${id}`, asset);
    }

    deleteFixedAsset(id: string): Observable<void> {
        return this.http.delete<void>(`${this.apiUrl}/assets-expenses/assets/${id}`);
    }

    runAssetDepreciation(id: string, asOf?: number): Observable<DepreciationEntry[]> {
        return this.http.post<DepreciationEntry[]>(`${this.apiUrl}/assets-expenses/assets/${id}/depreciation`, { asOf });
    }

    runAllDepreciation(asOf?: number): Observable<DepreciationEntry[]> {
        return this.http.post<DepreciationEntry[]>(`${this.apiUrl}/assets-expenses/assets/depreciation/run-all`, { asOf });
    }

    disposeAsset(id: string, disposal: AssetDisposal): Observable<AssetDisposal> {
        return this.http.post<AssetDisposal>(`${this.apiUrl}/assets-expenses/assets/${id}/dispose`, disposal);
    }

    getDepreciationEntries(): Observable<DepreciationEntry[]> {
        return this.http.get<DepreciationEntry[]>(`${this.apiUrl}/assets-expenses/depreciation`);
    }

    getAssetDisposals(): Observable<AssetDisposal[]> {
        return this.http.get<AssetDisposal[]>(`${this.apiUrl}/assets-expenses/disposals`);
    }

    getRentalContracts(): Observable<RentalContract[]> {
        return this.http.get<RentalContract[]>(`${this.apiUrl}/assets-expenses/rent-contracts`);
    }

    addRentalContract(contract: RentalContract): Observable<RentalContract> {
        return this.http.post<RentalContract>(`${this.apiUrl}/assets-expenses/rent-contracts`, contract);
    }

    updateRentalContract(id: string, contract: RentalContract): Observable<RentalContract> {
        return this.http.put<RentalContract>(`${this.apiUrl}/assets-expenses/rent-contracts/${id}`, contract);
    }

    deleteRentalContract(id: string): Observable<void> {
        return this.http.delete<void>(`${this.apiUrl}/assets-expenses/rent-contracts/${id}`);
    }

    amortizeRentalContract(id: string): Observable<RentalPayment[]> {
        return this.http.post<RentalPayment[]>(`${this.apiUrl}/assets-expenses/rent-contracts/${id}/amortize`, {});
    }

    getRentalPayments(): Observable<RentalPayment[]> {
        return this.http.get<RentalPayment[]>(`${this.apiUrl}/assets-expenses/rent-payments`);
    }

    addRentalPayment(payment: RentalPayment): Observable<RentalPayment> {
        return this.http.post<RentalPayment>(`${this.apiUrl}/assets-expenses/rent-payments`, payment);
    }

    deleteRentalPayment(id: string): Observable<void> {
        return this.http.delete<void>(`${this.apiUrl}/assets-expenses/rent-payments/${id}`);
    }

    // Notifications
    getNotifications(): Observable<AppNotification[]> {
        return this.http.get<AppNotification[]>(`${this.apiUrl}/notifications`);
    }

    getUnreadNotificationsCount(): Observable<{ count: number }> {
        return this.http.get<{ count: number }>(`${this.apiUrl}/notifications/unread-count`);
    }

    markNotificationRead(id: string): Observable<AppNotification> {
        return this.http.patch<AppNotification>(`${this.apiUrl}/notifications/${id}/read`, {});
    }

    // ACL
    getPermissions(): Observable<any[]> {
        return this.http.get<any[]>(`${this.apiUrl}/acl/permissions`);
    }

    getAclRoles(): Observable<any[]> {
        return this.http.get<any[]>(`${this.apiUrl}/acl/roles`);
    }

    getRolePermissions(roleId: string): Observable<any> {
        return this.http.get<any>(`${this.apiUrl}/acl/roles/${roleId}/permissions`);
    }

    setRolePermissions(roleId: string, permissionIds: string[]): Observable<any> {
        return this.http.put<any>(`${this.apiUrl}/acl/roles/${roleId}/permissions`, { permissionIds });
    }

    // Role Management
    getRoles(): Observable<RoleItem[]> {
        return this.http.get<RoleItem[]>(`${this.apiUrl}/roles`);
    }

    createRole(data: { name: string; description?: string }): Observable<RoleItem> {
        return this.http.post<RoleItem>(`${this.apiUrl}/roles`, data);
    }

    updateRole(id: string, data: { name: string; description?: string }): Observable<RoleItem> {
        return this.http.put<RoleItem>(`${this.apiUrl}/roles/${id}`, data);
    }

    deleteRole(id: string): Observable<any> {
        return this.http.delete<any>(`${this.apiUrl}/roles/${id}`);
    }
  getMemberExits(): Observable<any[]> {
    return this.http.get<any[]>(`${this.apiUrl}/member-exits`);
  }

  calculateMemberExit(memberId: string): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/member-exits/calculate/${memberId}`);
  }

  requestMemberExit(data: any): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/member-exits/request`, data);
  }

  approveMemberExit(id: string, payload: any): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/member-exits/${id}/approve`, payload);
  }

  payoutSavingsMemberExit(id: string, payload: any): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/member-exits/${id}/payout-savings`, payload);
  }

  payoutSharesMemberExit(id: string, payload: any): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/member-exits/${id}/payout-shares`, payload);
  }

  reverseMemberExit(id: string): Observable<any> {
    return this.http.post<any>(`${this.apiUrl}/member-exits/${id}/reverse`, {});
  }

  deleteMemberExit(id: string): import('rxjs').Observable<any> {
    return this.http.delete<any>(`${this.apiUrl}/member-exits/${id}`);
  }
}

export interface RoleItem {
    id: string;
    name: string;
    description: string;
    system: boolean;
    userCount: number;
  }
