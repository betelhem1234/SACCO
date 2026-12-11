import { createAction, props } from '@ngrx/store';
import { AppNotification } from '@sacco/shared-models';

export const loadNotifications = createAction('[NOTIFICATION] Load Notifications');
export const loadNotificationsSuccess = createAction('[NOTIFICATION] Load Notifications Success', props<{ notifications: AppNotification[] }>());
export const loadNotificationsFailure = createAction('[NOTIFICATION] Load Notifications Failure', props<{ error: any }>());

export const loadUnreadCount = createAction('[NOTIFICATION] Load Unread Count');
export const loadUnreadCountSuccess = createAction('[NOTIFICATION] Load Unread Count Success', props<{ count: number }>());
export const loadUnreadCountFailure = createAction('[NOTIFICATION] Load Unread Count Failure', props<{ error: any }>());

export const markNotificationRead = createAction('[NOTIFICATION] Mark Read', props<{ id: string }>());
export const markNotificationReadSuccess = createAction('[NOTIFICATION] Mark Read Success', props<{ notification: AppNotification }>());
export const markNotificationReadFailure = createAction('[NOTIFICATION] Mark Read Failure', props<{ error: any }>());

export const receivedNotification = createAction('[NOTIFICATION] Received', props<{ notification: AppNotification }>());

export const connectNotifications = createAction('[NOTIFICATION] Connect');