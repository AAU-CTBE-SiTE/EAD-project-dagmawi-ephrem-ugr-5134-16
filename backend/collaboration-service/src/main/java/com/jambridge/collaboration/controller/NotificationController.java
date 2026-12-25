package com.jambridge.collaboration.controller;

import com.jambridge.collaboration.dto.MarkAllReadResponse;
import com.jambridge.collaboration.dto.NotificationResponse;
import com.jambridge.collaboration.dto.UnreadCountResponse;
import com.jambridge.collaboration.service.NotificationService;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ResponseEntity<List<NotificationResponse>> listNotifications(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "false") boolean unreadOnly
    ) {
        UUID recipientId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(notificationService.listForRecipient(recipientId, unreadOnly));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<UnreadCountResponse> unreadCount(@AuthenticationPrincipal Jwt jwt) {
        UUID recipientId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(notificationService.countUnread(recipientId));
    }

    @PatchMapping("/{notificationId}/read")
    public ResponseEntity<NotificationResponse> markRead(
            @PathVariable UUID notificationId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID recipientId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(notificationService.markRead(notificationId, recipientId));
    }

    @PostMapping("/read-all")
    public ResponseEntity<MarkAllReadResponse> markAllRead(@AuthenticationPrincipal Jwt jwt) {
        UUID recipientId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(notificationService.markAllRead(recipientId));
    }
}
