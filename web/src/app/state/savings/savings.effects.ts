import { Injectable, inject } from '@angular/core';
import { ToastService } from '../../services/toast.service';
import { Actions, createEffect, ofType } from '@ngrx/effects';
import { of } from 'rxjs';
import { map, mergeMap, catchError, tap, switchMap } from 'rxjs/operators';
import { Saving } from '@sacco/shared-models';
import { ApiService } from '../../services/api.service';
import { httpErrorMessage } from '../../utils/http-error-message';
import {
    loadSavings, loadSavingsSuccess, loadSavingsFailure,
    addSaving, addSavingSuccess, addSavingFailure,
    updateSaving, updateSavingSuccess, updateSavingFailure,
    deleteSaving, deleteSavingSuccess, deleteSavingFailure,
    approveSaving, approveSavingSuccess, approveSavingFailure,
    rejectSaving, rejectSavingSuccess, rejectSavingFailure,
    reverseSaving, reverseSavingSuccess, reverseSavingFailure
} from './savings.actions';

@Injectable({ providedIn: 'root' })
export class SavingsEffects {
    private toastService = inject(ToastService);
    private actions$ = inject(Actions);
    private apiService = inject(ApiService);

    loadSavings$ = createEffect(() =>
        this.actions$.pipe(
            ofType(loadSavings),
            switchMap(() =>
                this.apiService.getSavings().pipe(
                    map(savings => loadSavingsSuccess({ savings })),
                    catchError(error => of(loadSavingsFailure({ error })))
                )
            )
        )
    );

    addSaving$ = createEffect(() =>
        this.actions$.pipe(
            ofType(addSaving),
            mergeMap(action =>
                this.apiService.addSaving(action.saving).pipe(
                    map((saving: Saving) => addSavingSuccess({ saving })),
                    tap(() => {
                        this.toastService.showSuccess("Saving successfully recorded");
                    }),
                    catchError(error => {
                        return of(addSavingFailure({ error }));
                    })
                )
            )
        )
    );

    updateSaving$ = createEffect(() =>
        this.actions$.pipe(
            ofType(updateSaving),
            mergeMap((action) => {
                const id = action.saving.id;
                if (!id) {
                    return of(updateSavingFailure({ error: new Error('Missing saving id') }));
                }
                return this.apiService.updateSaving(id, action.saving).pipe(
                    map((saving: Saving) => updateSavingSuccess({ saving })),
                    tap(() => this.toastService.showSuccess('Saving updated successfully')),
                    catchError((error) => {
                        
                        return of(updateSavingFailure({ error }));
                    })
                );
            })
        )
    );

    deleteSaving$ = createEffect(() =>
        this.actions$.pipe(
            ofType(deleteSaving),
            mergeMap(action =>
                this.apiService.deleteSaving(action.id).pipe(
                    map(() => deleteSavingSuccess({ id: action.id })),
                    tap(() => {
                        this.toastService.showSuccess("Saving successfully deleted");
                    }),
                    catchError(error => {
                        return of(deleteSavingFailure({ error }));
                    })
                )
            )
        )
    );

    approveSaving$ = createEffect(() =>
        this.actions$.pipe(
            ofType(approveSaving),
            mergeMap(action =>
                this.apiService.approveSaving(action.id).pipe(
                    map((saving: Saving) => approveSavingSuccess({ saving })),
                    tap(() => {
                        this.toastService.showSuccess("Saving approved and posted to ledger");
                    }),
                    catchError(error => {
                        
                        return of(approveSavingFailure({ error }));
                    })
                )
            )
        )
    );

    rejectSaving$ = createEffect(() =>
        this.actions$.pipe(
            ofType(rejectSaving),
            mergeMap(action =>
                this.apiService.rejectSaving(action.id).pipe(
                    map((saving: Saving) => rejectSavingSuccess({ saving })),
                    tap(() => {
                        this.toastService.showSuccess("Saving rejected");
                    }),
                    catchError(error => {
                        
                        return of(rejectSavingFailure({ error }));
                    })
                )
            )
        )
    );

    reverseSaving$ = createEffect(() =>
        this.actions$.pipe(
            ofType(reverseSaving),
            mergeMap(action =>
                this.apiService.reverseSaving(action.id).pipe(
                    map((saving: Saving) => reverseSavingSuccess({ saving })),
                    tap(() => {
                        this.toastService.showSuccess("Saving reversed to pending");
                    }),
                    catchError(error => {
                        
                        return of(reverseSavingFailure({ error }));
                    })
                )
            )
        )
    );
}
