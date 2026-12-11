import { Injectable, inject } from '@angular/core';
import { ToastService } from '../../services/toast.service';
import { Actions, createEffect, ofType } from '@ngrx/effects';
import { of } from 'rxjs';
import { map, mergeMap, catchError, tap, switchMap } from 'rxjs/operators';
import { ShareTransfer } from '@sacco/shared-models';
import { ApiService } from '../../services/api.service';
import {
    loadShareTransfers, loadShareTransfersSuccess, loadShareTransfersFailure,
    addShareTransfer, addShareTransferSuccess, addShareTransferFailure,
    updateShareTransfer, updateShareTransferSuccess, updateShareTransferFailure,
    deleteShareTransfer, deleteShareTransferSuccess, deleteShareTransferFailure
} from './share-transfers.actions';

@Injectable({ providedIn: 'root' })
export class ShareTransfersEffects {
    private toastService = inject(ToastService);
    private actions$ = inject(Actions);
    private apiService = inject(ApiService);

    loadShareTransfers$ = createEffect(() =>
        this.actions$.pipe(
            ofType(loadShareTransfers),
            switchMap(() =>
                this.apiService.getShareTransfers().pipe(
                    map(shareTransfers => loadShareTransfersSuccess({ shareTransfers })),
                    catchError(error => of(loadShareTransfersFailure({ error })))
                )
            )
        )
    );

    addShareTransfer$ = createEffect(() =>
        this.actions$.pipe(
            ofType(addShareTransfer),
            mergeMap(action =>
                this.apiService.addShareTransfer(action.shareTransfer).pipe(
                    map((shareTransfer: ShareTransfer) => addShareTransferSuccess({ shareTransfer })),
                    catchError(error => {
                        return of(addShareTransferFailure({ error }));
                    })
                )
            )
        )
    );

    updateShareTransfer$ = createEffect(() =>
        this.actions$.pipe(
            ofType(updateShareTransfer),
            mergeMap(() => of(updateShareTransferFailure({ error: new Error('Share transfer edit is not supported. Delete and re-create.') })))
        )
    );

    deleteShareTransfer$ = createEffect(() =>
        this.actions$.pipe(
            ofType(deleteShareTransfer),
            mergeMap(action =>
                this.apiService.deleteShareTransfer(action.id).pipe(
                    map(() => deleteShareTransferSuccess({ id: action.id })),
                    catchError(error => {
                        return of(deleteShareTransferFailure({ error }));
                    })
                )
            )
        )
    );
}
