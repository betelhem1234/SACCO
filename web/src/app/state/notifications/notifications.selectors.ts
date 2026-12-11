import { createFeatureSelector, createSelector } from '@ngrx/store';
import { NotificationState } from './notifications.reducer';

export const selectNotificationState = createFeatureSelector<NotificationState>('notifications');

export const selectAllNotifications = createSelector(
    selectNotificationState,
    (state) => state.notifications
);

export const selectUnreadCount = createSelector(
    selectNotificationState,
    (state) => state.unreadCount
);

export const selectNotificationsStatus = createSelector(
    selectNotificationState,
    (state) => state.status
);