import { Injectable, inject } from '@angular/core';
import { ToastService } from '../../services/toast.service';
import { Actions, createEffect, ofType } from '@ngrx/effects';
import { of } from 'rxjs';
import { map, mergeMap, catchError, tap, switchMap } from 'rxjs/operators';
import { Dividend } from '@sacco/shared-models';
import { ApiService } from '../../services/api.service';
import {
    loadDividends, loadDividendsSuccess, loadDividendsFailure,
    loadDividendDetail, loadDividendDetailSuccess, loadDividendDetailFailure,
    previewDividend, previewDividendSuccess, previewDividendFailure,
    generateDividend, generateDividendSuccess, generateDividendFailure,
    publishDividend, publishDividendSuccess, publishDividendFailure,
    deleteDividend, deleteDividendSuccess, deleteDividendFailure
} from './dividends.actions';

@Injectable({ providedIn: 'root' })
export class DividendsEffects {
    private toastService = inject(ToastService);
    private actions$ = inject(Actions);
    private apiService = inject(ApiService);

    loadDividends$ = createEffect(() =>
        this.actions$.pipe(
            ofType(loadDividends),
            switchMap(() =>
                this.apiService.getDividends().pipe(
                    map(dividends => loadDividendsSuccess({ dividends })),
                    catchError(error => of(loadDividendsFailure({ error })))
                )
            )
        )
    );

    loadDividendDetail$ = createEffect(() =>
        this.actions$.pipe(
            ofType(loadDividendDetail),
            switchMap(({ id }) =>
                this.apiService.getDividend(id).pipe(
                    map(detail => loadDividendDetailSuccess({ detail })),
                    catchError(error => of(loadDividendDetailFailure({ error })))
                )
            )
        )
    );

    previewDividend$ = createEffect(() =>
        this.actions$.pipe(
            ofType(previewDividend),
            switchMap(({ startDate, endDate }) =>
                this.apiService.previewDividend(startDate, endDate).pipe(
                    map(preview => previewDividendSuccess({ preview })),
                    catchError(error => of(previewDividendFailure({ error })))
                )
            )
        )
    );

    generateDividend$ = createEffect(() =>
        this.actions$.pipe(
            ofType(generateDividend),
            mergeMap(({ payload }) =>
                this.apiService.generateDividend(payload).pipe(
                    map((dividend: Dividend) => generateDividendSuccess({ dividend })),
                    tap(() => this.toastService.showSuccess('Dividend generated and distributed to members')),
                    catchError(error => {
                        return of(generateDividendFailure({ error }));
                    })
                )
            )
        )
    );

    publishDividend$ = createEffect(() =>
        this.actions$.pipe(
            ofType(publishDividend),
            mergeMap(({ id }) =>
                this.apiService.publishDividend(id).pipe(
                    map((dividend: Dividend) => publishDividendSuccess({ dividend })),
                    tap(() => this.toastService.showSuccess('Dividend published and posted to the ledger')),
                    catchError(error => {
                        return of(publishDividendFailure({ error }));
                    })
                )
            )
        )
    );

    deleteDividend$ = createEffect(() =>
        this.actions$.pipe(
            ofType(deleteDividend),
            mergeMap(({ id }) =>
                this.apiService.deleteDividend(id).pipe(
                    map(() => deleteDividendSuccess({ id })),
                    tap(() => this.toastService.showSuccess('Dividend deleted')),
                    catchError(error => {
                        return of(deleteDividendFailure({ error }));
                    })
                )
            )
        )
    );
}