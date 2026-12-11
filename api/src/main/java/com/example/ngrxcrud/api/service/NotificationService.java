package com.example.ngrxcrud.api.service;

import com.example.ngrxcrud.api.model.AppNotification;
import com.example.ngrxcrud.api.model.User;
import com.example.ngrxcrud.api.model.UserStatus;
import com.example.ngrxcrud.api.repository.NotificationRepository;
import com.example.ngrxcrud.api.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

/**
 * Delivers in-app notifications over STOMP/WebSocket (via SimpMessagingTemplate)
 * and persists every notification so unread state and history survive
 * reconnects. Recipients are employees (users), never members.
 */
@Service
public class NotificationService {

    public static final String USER_QUEUE = "/queue/notifications-user";

    /**
     * Deterministic broker queue key for a single employee email. RabbitMQ
     * creates the queue (/queue/notifications-user{key}) durably on first
     * SEND or SUBSCRIBE, so live pushes work even under a pure broker-relay
     * STOMP broker (no Spring /user/ registry indirection required).
     */
    public static String userQueueKey(String email) {
        return email.replaceAll("[^a-zA-Z0-9.\\-_]", "_");
    }

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SimpMessagingTemplate simpMessagingTemplate;

    /**
     * Notifies a single user: persists the notification and pushes it live to
     * the user's WebSocket queue when they are connected.
     */
    public AppNotification notifyUser(UUID userId, String type, String title, String message,
                                      String refType, UUID refId) {
        if (userId == null) {
            return null;
        }
        AppNotification notification = AppNotification.builder()
                .userId(userId)
                .type(type)
                .title(title)
                .message(message)
                .refType(refType)
                .refId(refId)
                .createdAt(System.currentTimeMillis())
                .build();
        AppNotification saved = notificationRepository.save(notification);

        userRepository.findById(userId).ifPresent(user ->
                simpMessagingTemplate.convertAndSend(USER_QUEUE + userQueueKey(user.getEmail()), saved));

        return saved;
    }

    /**
     * Notifies every active user whose role grants the given permission (for
     * example SAVING_APPROVE when a new saving awaits approval).
     */
    public List<AppNotification> notifyApprovers(String permission, String type, String title,
                                                 String message, String refType, UUID refId) {
        List<User> approvers = userRepository.findUsersWithPermission(permission, UserStatus.ACTIVE);
        return approvers.stream()
                .map(user -> notifyUser(user.getId(), type, title, message, refType, refId))
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    public List<AppNotification> notificationsForUser(UUID userId) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public long unreadCount(UUID userId) {
        return notificationRepository.countByUserIdAndReadAtIsNull(userId);
    }

    public AppNotification markRead(UUID id, UUID userId) {
        AppNotification notification = notificationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification not found"));
        if (!notification.getUserId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot read another user's notification");
        }
        if (notification.getReadAt() == null) {
            notification.setReadAt(System.currentTimeMillis());
            notificationRepository.save(notification);
        }
        return notification;
    }
}