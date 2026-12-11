package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.model.AppNotification;
import com.example.ngrxcrud.api.service.NotificationService;
import com.example.ngrxcrud.api.util.SecurityUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * In-app notifications for the authenticated employee. All queries are scoped
 * to the caller's own user id, so no further permission is required.
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    @Autowired
    private NotificationService notificationService;

    @GetMapping
    public List<AppNotification> myNotifications() {
        return notificationService.notificationsForUser(SecurityUtil.currentUserId());
    }

    @GetMapping("/unread-count")
    public Map<String, Object> unreadCount() {
        return Map.of("count", notificationService.unreadCount(SecurityUtil.currentUserId()));
    }

    @PatchMapping("/{id}/read")
    public AppNotification markRead(@PathVariable UUID id) {
        return notificationService.markRead(id, SecurityUtil.currentUserId());
    }
}