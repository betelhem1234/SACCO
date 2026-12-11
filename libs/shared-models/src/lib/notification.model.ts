export interface AppNotification {
    id?: string;
    userId?: string;
    type: string;
    title: string;
    message: string;
    refType?: string;
    refId?: string;
    readAt?: number | null;
    createdAt: number;
}

export interface NotificationDtos {
    notifications: AppNotification[];
    unreadCount: number;
}