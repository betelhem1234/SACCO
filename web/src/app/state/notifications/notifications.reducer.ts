import { createReducer, on } from '@ngrx/store';
import { AppNotification } from '@sacco/shared-models';
import {
    loadNotifications, loadNotificationsSuccess, loadNotificationsFailure,
    loadUnreadCount, loadUnreadCountSuccess, loadUnreadCountFailure,
    markNotificationRead, markNotificationReadSuccess, markNotificationReadFailure,
    receivedNotification,
} from './notifications.actions';

export interface NotificationState {
    notifications: AppNotification[];
    unreadCount: number;
    status: 'idle' | 'loading' | 'success' | 'error';
    errorMessage?: string | null;
}

export const initialState: NotificationState = {
    notifications: [],
    unreadCount: 0,
    status: 'idle',
    errorMessage: null
};

export const notificationReducer = createReducer(
    initialState,
    on(loadNotifications, (state) => ({
        ...state,
        status: 'loading' as const
    })),
    on(loadNotificationsSuccess, (state, { notifications }) => ({
        ...state,
        notifications: [...(notifications || [])].sort((a, b) => b.createdAt - a.createdAt),
        status: 'success' as const
    })),
    on(loadNotificationsFailure, (state, { error }) => ({
        ...state,
        status: 'error' as const,
        errorMessage: error
    })),
    on(loadUnreadCount, (state) => ({ ...state })),
    on(loadUnreadCountSuccess, (state, { count }) => ({
        ...state,
        unreadCount: count
    })),
    on(loadUnreadCountFailure, (state, { error }) => ({
        ...state,
        errorMessage: error
    })),
    on(markNotificationRead, (state) => ({ ...state })),
    on(markNotificationReadSuccess, (state, { notification }) => ({
        ...state,
        notifications: state.notifications.map(n => n.id === notification.id ? notification : n),
        unreadCount: Math.max(0, state.unreadCount - (notification.readAt ? 1 : 0))
    })),
    on(markNotificationReadFailure, (state, { error }) => ({
        ...state,
        errorMessage: error
    })),
    on(receivedNotification, (state, { notification }) => {
        if (state.notifications.some(n => n.id === notification.id)) {
            return state;
        }
        return {
            ...state,
            notifications: [notification, ...state.notifications],
            unreadCount: state.unreadCount + (notification.readAt ? 0 : 1)
        };
    })
);