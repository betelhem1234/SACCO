import { Injectable, inject } from '@angular/core';
import { Actions, createEffect, ofType } from '@ngrx/effects';
import { Store } from '@ngrx/store';
import { of } from 'rxjs';
import { map, mergeMap, catchError, tap, withLatestFrom } from 'rxjs/operators';
import { MatSnackBar } from '@angular/material/snack-bar';
import { NotificationService } from '../../services/notification.service';
import { ApiService } from '../../services/api.service';
import { selectUser } from '../auth/auth.selectors';
import { loginSuccess, refreshTokenSuccess } from '../auth/auth.actions';
import {
    loadNotifications, loadNotificationsSuccess, loadNotificationsFailure,
    loadUnreadCount, loadUnreadCountSuccess, loadUnreadCountFailure,
    markNotificationRead, markNotificationReadSuccess, markNotificationReadFailure,
    receivedNotification, connectNotifications,
} from './notifications.actions';

@Injectable({ providedIn: 'root' })
export class NotificationsEffects {
    private actions$ = inject(Actions);
    private apiService = inject(ApiService);
    private notificationService = inject(NotificationService);
    private snackBar = inject(MatSnackBar);
    private store = inject(Store);

    loadNotifications$ = createEffect(() =>
        this.actions$.pipe(
            ofType(loadNotifications),
            mergeMap(() =>
                this.apiService.getNotifications().pipe(
                    map(notifications => loadNotificationsSuccess({ notifications })),
                    catchError(error => of(loadNotificationsFailure({ error })))
                )
            )
        )
    );

    loadUnreadCount$ = createEffect(() =>
        this.actions$.pipe(
            ofType(loadUnreadCount),
            mergeMap(() =>
                this.apiService.getUnreadNotificationsCount().pipe(
                    map(res => loadUnreadCountSuccess({ count: res.count })),
                    catchError(error => of(loadUnreadCountFailure({ error })))
                )
            )
        )
    );

    markNotificationRead$ = createEffect(() =>
        this.actions$.pipe(
            ofType(markNotificationRead),
            mergeMap(action =>
                this.apiService.markNotificationRead(action.id).pipe(
                    map(notification => markNotificationReadSuccess({ notification })),
                    catchError(error => of(markNotificationReadFailure({ error })))
                )
            )
        )
    );

    wsNotifications$ = createEffect(() =>
        this.notificationService.messages$.pipe(
            map(notification => receivedNotification({ notification }))
        )
    );

    connect$ = createEffect(() =>
        this.actions$.pipe(
            ofType(connectNotifications, loginSuccess, refreshTokenSuccess),
            withLatestFrom(this.store.select(selectUser)),
            tap(([, user]) =>
                this.notificationService.connect(localStorage.getItem('token'), user?.email)
            )
        ),
        { dispatch: false }
    );

    toast$ = createEffect(() =>
        this.actions$.pipe(
            ofType(receivedNotification),
            tap(({ notification }) => {
                this.snackBar.open(`${notification.title}: ${notification.message}`, 'Close', {
                    duration: 6000,
                    panelClass: ['mat-tooltip-panel']
                });
            })
        ),
        { dispatch: false }
    );
}