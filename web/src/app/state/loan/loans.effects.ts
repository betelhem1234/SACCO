import { Injectable, inject } from '@angular/core';
import { ToastService } from '../../services/toast.service';
import { Actions, createEffect, ofType } from '@ngrx/effects';
import { of } from 'rxjs';
import { map, mergeMap, catchError, tap } from 'rxjs/operators';
import { ApiService } from '../../services/api.service';
import { Loan } from '@sacco/shared-models';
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
} from '../loan/loans.actions';

@Injectable({ providedIn: 'root' })
export class LoansEffects {
    private toastService = inject(ToastService);
    private actions$ = inject(Actions);
    private api = inject(ApiService);

    loadRequests$ = createEffect(() =>
        this.actions$.pipe(
            ofType(loadLoanRequests),
            mergeMap(() =>
                this.api.getLoanRequests().pipe(
                    map(requests => loadLoanRequestsSuccess({ requests })),
                    catchError(error => of(loadLoanRequestsFailure({ error })))
                )
            )
        )
    );

    submitRequest$ = createEffect(() =>
        this.actions$.pipe(
            ofType(submitLoanRequest),
            mergeMap(({ request }) =>
                this.api.submitLoanRequest(request).pipe(
                    map(r => submitLoanRequestSuccess({ request: r })),
                    tap(() => this.toastService.showSuccess('Loan request submitted successfully')),
                    catchError(error => {
                        return of(submitLoanRequestFailure({ error }));
                    })
                )
            )
        )
    );

    verifyDocs$ = createEffect(() =>
        this.actions$.pipe(
            ofType(verifyLoanDocs),
            mergeMap(({ requestId, note }) =>
                this.api.verifyLoanDocs(requestId, note).pipe(
                    map(request => verifyLoanDocsSuccess({ request })),
                    tap(() => this.toastService.showSuccess('Documents verified successfully')),
                    catchError(error => {
                        
                        return of(verifyLoanDocsFailure({ error }));
                    })
                )
            )
        )
    );

    auditReview$ = createEffect(() =>
        this.actions$.pipe(
            ofType(auditLoanReview),
            mergeMap(({ requestId, note }) =>
                this.api.auditLoanReview(requestId, note).pipe(
                    map(request => auditLoanReviewSuccess({ request })),
                    tap(() => this.toastService.showSuccess('Auditor review completed successfully')),
                    catchError(error => {
                        
                        return of(auditLoanReviewFailure({ error }));
                    })
                )
            )
        )
    );

    rejectRequest$ = createEffect(() =>
        this.actions$.pipe(
            ofType(rejectLoanRequest),
            mergeMap(({ requestId }) =>
                this.api.rejectLoanRequest(requestId).pipe(
                    map(request => rejectLoanRequestSuccess({ request })),
                    tap(() => this.toastService.showSuccess('Loan request rejected')),
                    catchError(error => {
                        
                        return of(rejectLoanRequestFailure({ error }));
                    })
                )
            )
        )
    );

    approveRequest$ = createEffect(() =>
        this.actions$.pipe(
            ofType(approveLoanRequest),
            mergeMap(({ requestId, approvedBy, payload }) =>
                this.api.approveLoanRequest(requestId, payload || (approvedBy ? { approvedBy } : undefined)).pipe(
                    map((loan: Loan) => approveLoanRequestSuccess({ loan })),
                    tap(() => this.toastService.showSuccess('Loan approved and schedule generated')),
                    catchError(error => {
                        
                        return of(approveLoanRequestFailure({ error }));
                    })
                )
            )
        )
    );

    loadLoans$ = createEffect(() =>
        this.actions$.pipe(
            ofType(loadLoans),
            mergeMap(() =>
                this.api.getLoans().pipe(
                    map(loans => loadLoansSuccess({ loans })),
                    catchError(error => of(loadLoansFailure({ error })))
                )
            )
        )
    );

    disburse$ = createEffect(() =>
        this.actions$.pipe(
            ofType(disburseLoan),
            mergeMap(({ loanId, payload }) =>
                this.api.disburseLoan(loanId, payload).pipe(
                    map((loan: Loan) => disburseLoanSuccess({ loan })),
                    tap(() => this.toastService.showSuccess('Loan disbursed successfully')),
                    catchError(error => {
                        return of(disburseLoanFailure({ error }));
                    })
                )
            )
        )
    );

    repay$ = createEffect(() =>
        this.actions$.pipe(
            ofType(repayLoan),
            mergeMap(({ loanId, payload }) =>
                this.api.repayLoan(loanId, payload).pipe(
                    map((loan: Loan) => repayLoanSuccess({ loan })),
                    tap(() => this.toastService.showSuccess('Repayment processed successfully')),
                    catchError(error => {
                        return of(repayLoanFailure({ error }));
                    })
                )
            )
        )
    );

    loadSchedule$ = createEffect(() =>
        this.actions$.pipe(
            ofType(loadLoanSchedule),
            mergeMap(({ loanId }) =>
                this.api.getLoanSchedule(loanId).pipe(
                    map(schedule => loadLoanScheduleSuccess({ loanId, schedule })),
                    catchError(error => of(loadLoanScheduleFailure({ error })))
                )
            )
        )
    );

    reverseLoanStage$ = createEffect(() =>
        this.actions$.pipe(
            ofType(reverseLoanStage),
            mergeMap(({ requestId, reason }) =>
                this.api.reverseLoanRequestStage(requestId, reason).pipe(
                    map(request => reverseLoanStageSuccess({ request })),
                    tap(() => this.toastService.showSuccess('Loan request stage reversed successfully')),
                    catchError(error => {
                        
                        return of(reverseLoanStageFailure({ error }));
                    })
                )
            )
        )
    );

    reverseDisbursement$ = createEffect(() =>
        this.actions$.pipe(
            ofType(reverseDisbursement),
            mergeMap(({ loanId, reason }) =>
                this.api.reverseDisbursement(loanId, reason).pipe(
                    map((loan: Loan) => reverseDisbursementSuccess({ loan })),
                    tap(() => this.toastService.showSuccess('Disbursement reversed successfully. Loan is now APPROVED.')),
                    catchError(error => {
                        
                        return of(reverseDisbursementFailure({ error }));
                    })
                )
            )
        )
    );
}
