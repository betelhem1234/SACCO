import { Injectable } from '@angular/core';
import { Client, IMessage } from '@stomp/stompjs';
import { Subject } from 'rxjs';
import { AppNotification } from '@sacco/shared-models';

@Injectable({
    providedIn: 'root'
})
export class NotificationService {
    private client: Client | null = null;
    private messagesSubject = new Subject<AppNotification>();
    messages$ = this.messagesSubject.asObservable();

    /**
     * Deterministic broker queue key from a single employee email — must match
     * the backend's NotificationService.userQueueKey exactly, since RabbitMQ
     * derives the queue name from this key. Broker-native (/queue/...) so it
     * works under a pure STOMP relay with no Spring /user/ registry.
     */
    static userQueueKey(email: string): string {
        return email.replace(/[^a-zA-Z0-9.\-_]/g, '_');
    }

    connect(token: string | null | undefined, email: string | null | undefined) {
        this.disconnect();

        if (!token || !email) return;

        const proto = window.location.protocol === 'https:' ? 'wss' : 'ws';
        const url = `${proto}://${window.location.host}/sacco/ws`;

        const client = new Client({
            brokerURL: url,
            connectHeaders: {
                Authorization: `Bearer ${token}`
            },
            reconnectDelay: 5000,
            heartbeatIncoming: 0,
            heartbeatOutgoing: 0,
            onConnect: () => {
                const queue = `/queue/notifications-user${NotificationService.userQueueKey(email)}`;
                client.subscribe(queue, (message: IMessage) => {
                    try {
                        const notification = JSON.parse(message.body) as AppNotification;
                        notification.createdAt = notification.createdAt ?? Date.now();
                        this.messagesSubject.next(notification);
                    } catch {
                        // Ignore malformed frames.
                    }
                });
            },
            onStompError: (frame) => {
                console.error('[notifications] STOMP error', frame.headers['message']);
                client.deactivate();
            },
            onWebSocketError: () => {
                // Leave reconnectDelay to retry.
            }
        });

        this.client = client;
        client.activate();
    }

    disconnect() {
        if (this.client) {
            this.client.deactivate();
            this.client = null;
        }
    }
}