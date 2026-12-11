import { createAction, props } from '@ngrx/store';
import { LoanRequest, Loan, LoanApprovalRequest, LoanSchedule, DisburseRequest, RepaymentRequest } from '@sacco/shared-models';

// ─── Loan Requests ────────────────────────────────────────────────────────────
export const loadLoanRequests = createAction('[LOAN] Load Loan Requests');
export const loadLoanRequestsSuccess = createAction('[LOAN] Load Loan Requests Success', props<{ requests: LoanRequest[] }>());
export const loadLoanRequestsFailure = createAction('[LOAN] Load Loan Requests Failure', props<{ error: any }>());

export const submitLoanRequest = createAction('[LOAN] Submit Loan Request', props<{ request: LoanRequest }>());
export const submitLoanRequestSuccess = createAction('[LOAN] Submit Loan Request Success', props<{ request: LoanRequest }>());
export const submitLoanRequestFailure = createAction('[LOAN] Submit Loan Request Failure', props<{ error: any }>());

export const verifyLoanDocs = createAction('[LOAN] Verify Loan Docs', props<{ requestId: string; note?: string }>());
export const verifyLoanDocsSuccess = createAction('[LOAN] Verify Loan Docs Success', props<{ request: LoanRequest }>());
export const verifyLoanDocsFailure = createAction('[LOAN] Verify Loan Docs Failure', props<{ error: any }>());

export const auditLoanReview = createAction('[LOAN] Audit Loan Review', props<{ requestId: string; note?: string }>());
export const auditLoanReviewSuccess = createAction('[LOAN] Audit Loan Review Success', props<{ request: LoanRequest }>());
export const auditLoanReviewFailure = createAction('[LOAN] Audit Loan Review Failure', props<{ error: any }>());

export const rejectLoanRequest = createAction('[LOAN] Reject Loan Request', props<{ requestId: string }>());
export const rejectLoanRequestSuccess = createAction('[LOAN] Reject Loan Request Success', props<{ request: LoanRequest }>());
export const rejectLoanRequestFailure = createAction('[LOAN] Reject Loan Request Failure', props<{ error: any }>());

export const approveLoanRequest = createAction('[LOAN] Approve Loan Request', props<{ requestId: string; approvedBy?: string; payload?: LoanApprovalRequest }>());
export const approveLoanRequestSuccess = createAction('[LOAN] Approve Loan Request Success', props<{ loan: Loan }>());
export const approveLoanRequestFailure = createAction('[LOAN] Approve Loan Request Failure', props<{ error: any }>());

// ─── Loans ────────────────────────────────────────────────────────────────────
export const loadLoans = createAction('[LOAN] Load Loans');
export const loadLoansSuccess = createAction('[LOAN] Load Loans Success', props<{ loans: Loan[] }>());
export const loadLoansFailure = createAction('[LOAN] Load Loans Failure', props<{ error: any }>());

export const disburseLoan = createAction('[LOAN] Disburse Loan', props<{ loanId: string; payload: DisburseRequest }>());
export const disburseLoanSuccess = createAction('[LOAN] Disburse Loan Success', props<{ loan: Loan }>());
export const disburseLoanFailure = createAction('[LOAN] Disburse Loan Failure', props<{ error: any }>());

export const repayLoan = createAction('[LOAN] Repay Loan', props<{ loanId: string; payload: RepaymentRequest }>());
export const repayLoanSuccess = createAction('[LOAN] Repay Loan Success', props<{ loan: Loan }>());
export const repayLoanFailure = createAction('[LOAN] Repay Loan Failure', props<{ error: any }>());

// ─── Schedule ─────────────────────────────────────────────────────────────────
export const loadLoanSchedule = createAction('[LOAN] Load Schedule', props<{ loanId: string }>());
export const loadLoanScheduleSuccess = createAction('[LOAN] Load Schedule Success', props<{ loanId: string; schedule: LoanSchedule[] }>());
export const loadLoanScheduleFailure = createAction('[LOAN] Load Schedule Failure', props<{ error: any }>());

// ─── Reversals ────────────────────────────────────────────────────────────────
export const reverseLoanStage = createAction('[LOAN] Reverse Loan Stage', props<{ requestId: string; reason?: string }>());
export const reverseLoanStageSuccess = createAction('[LOAN] Reverse Loan Stage Success', props<{ request: LoanRequest }>());
export const reverseLoanStageFailure = createAction('[LOAN] Reverse Loan Stage Failure', props<{ error: any }>());

export const reverseDisbursement = createAction('[LOAN] Reverse Disbursement', props<{ loanId: string; reason?: string }>());
export const reverseDisbursementSuccess = createAction('[LOAN] Reverse Disbursement Success', props<{ loan: Loan }>());
export const reverseDisbursementFailure = createAction('[LOAN] Reverse Disbursement Failure', props<{ error: any }>());
