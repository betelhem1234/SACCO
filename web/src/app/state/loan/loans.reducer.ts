import { createReducer, on } from '@ngrx/store';
import { LoanRequest, Loan, LoanSchedule } from '@sacco/shared-models';
import {
    loadLoanRequests, loadLoanRequestsSuccess, loadLoanRequestsFailure,
    submitLoanRequest, submitLoanRequestSuccess, submitLoanRequestFailure,
    verifyLoanDocs, verifyLoanDocsSuccess, verifyLoanDocsFailure,
    auditLoanReview, auditLoanReviewSuccess, auditLoanReviewFailure,
    rejectLoanRequest, rejectLoanRequestSuccess, rejectLoanRequestFailure,
    approveLoanRequest, approveLoanRequestSuccess, approveLoanRequestFailure,
    loadLoans, loadLoansSuccess, loadLoansFailure,
    disburseLoan, disburseLoanSuccess, disburseLoanFailure,
    repayLoan, repayLoanSuccess, repayLoanFailure,
    loadLoanSchedule, loadLoanScheduleSuccess, loadLoanScheduleFailure,
    reverseLoanStage, reverseLoanStageSuccess, reverseLoanStageFailure,
    reverseDisbursement, reverseDisbursementSuccess, reverseDisbursementFailure,
} from './loans.actions';

export interface LoanState {
    requests: LoanRequest[];
    loans: Loan[];
    schedulesByLoanId: Record<string, LoanSchedule[]>;
    status: 'idle' | 'loading' | 'success' | 'error';
    errorMessage?: string | null;
}

export const initialLoanState: LoanState = {
    requests: [],
    loans: [],
    schedulesByLoanId: {},
    status: 'idle',
    errorMessage: null,
};

export const loanReducer = createReducer(
    initialLoanState,

    // Load requests
    on(loadLoanRequests, (s) => ({ ...s, status: 'loading' as const })),
    on(loadLoanRequestsSuccess, (s, { requests }) => ({ ...s, requests, status: 'success' as const })),
    on(loadLoanRequestsFailure, (s, { error }) => ({ ...s, status: 'error' as const, errorMessage: error })),

    // Submit request
    on(submitLoanRequest, (s) => ({ ...s, status: 'loading' as const })),
    on(submitLoanRequestSuccess, (s, { request }) => ({ ...s, requests: [...s.requests, request], status: 'success' as const })),
    on(submitLoanRequestFailure, (s, { error }) => ({ ...s, status: 'error' as const, errorMessage: error })),

    // Verify docs
    on(verifyLoanDocs, (s) => ({ ...s, status: 'loading' as const })),
    on(verifyLoanDocsSuccess, (s, { request }) => ({
        ...s,
        requests: s.requests.map(r => r.id === request.id ? request : r),
        status: 'success' as const,
    })),
    on(verifyLoanDocsFailure, (s, { error }) => ({ ...s, status: 'error' as const, errorMessage: error })),

    // Audit review
    on(auditLoanReview, (s) => ({ ...s, status: 'loading' as const })),
    on(auditLoanReviewSuccess, (s, { request }) => ({
        ...s,
        requests: s.requests.map(r => r.id === request.id ? request : r),
        status: 'success' as const,
    })),
    on(auditLoanReviewFailure, (s, { error }) => ({ ...s, status: 'error' as const, errorMessage: error })),

    // Reject request
    on(rejectLoanRequest, (s) => ({ ...s, status: 'loading' as const })),
    on(rejectLoanRequestSuccess, (s, { request }) => ({
        ...s,
        requests: s.requests.map(r => r.id === request.id ? request : r),
        status: 'success' as const,
    })),
    on(rejectLoanRequestFailure, (s, { error }) => ({ ...s, status: 'error' as const, errorMessage: error })),

    // Approve request (replaces matching request with APPROVED, adds new loan)
    on(approveLoanRequest, (s) => ({ ...s, status: 'loading' as const })),
    on(approveLoanRequestSuccess, (s, { loan }) => ({
        ...s,
        loans: [...s.loans, loan],
        requests: s.requests.map(r => r.id === loan.loanRequestId ? { ...r, status: 'APPROVED' as const, approvedAmount: loan.approvedAmount } : r),
        status: 'success' as const,
    })),
    on(approveLoanRequestFailure, (s, { error }) => ({ ...s, status: 'error' as const, errorMessage: error })),

    // Load loans
    on(loadLoans, (s) => ({ ...s, status: 'loading' as const })),
    on(loadLoansSuccess, (s, { loans }) => ({ ...s, loans, status: 'success' as const })),
    on(loadLoansFailure, (s, { error }) => ({ ...s, status: 'error' as const, errorMessage: error })),

    // Disburse
    on(disburseLoan, (s) => ({ ...s, status: 'loading' as const })),
    on(disburseLoanSuccess, (s, { loan }) => ({
        ...s,
        loans: s.loans.map(l => l.id === loan.id ? loan : l),
        status: 'success' as const,
    })),
    on(disburseLoanFailure, (s, { error }) => ({ ...s, status: 'error' as const, errorMessage: error })),

    // Repay
    on(repayLoan, (s) => ({ ...s, status: 'loading' as const })),
    on(repayLoanSuccess, (s, { loan }) => ({
        ...s,
        loans: s.loans.map(l => l.id === loan.id ? loan : l),
        status: 'success' as const,
    })),
    on(repayLoanFailure, (s, { error }) => ({ ...s, status: 'error' as const, errorMessage: error })),

    // Schedule
    on(loadLoanSchedule, (s) => ({ ...s, status: 'loading' as const })),
    on(loadLoanScheduleSuccess, (s, { loanId, schedule }) => ({
        ...s,
        schedulesByLoanId: { ...s.schedulesByLoanId, [loanId]: schedule },
        status: 'success' as const,
    })),
    on(loadLoanScheduleFailure, (s, { error }) => ({ ...s, status: 'error' as const, errorMessage: error })),

    // Reverse loan stage
    on(reverseLoanStage, (s) => ({ ...s, status: 'loading' as const })),
    on(reverseLoanStageSuccess, (s, { request }) => ({
        ...s,
        requests: s.requests.map(r => r.id === request.id ? request : r),
        loans: s.loans.filter(l => l.loanRequestId !== request.id),
        status: 'success' as const,
    })),
    on(reverseLoanStageFailure, (s, { error }) => ({ ...s, status: 'error' as const, errorMessage: error })),

    // Reverse disbursement
    on(reverseDisbursement, (s) => ({ ...s, status: 'loading' as const })),
    on(reverseDisbursementSuccess, (s, { loan }) => ({
        ...s,
        loans: s.loans.map(l => l.id === loan.id ? loan : l),
        status: 'success' as const,
    })),
    on(reverseDisbursementFailure, (s, { error }) => ({ ...s, status: 'error' as const, errorMessage: error })),
);
