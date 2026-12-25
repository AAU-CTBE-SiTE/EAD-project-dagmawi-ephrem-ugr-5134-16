package com.jambridge.collaboration.service;

import com.jambridge.collaboration.dto.MarkAllReadResponse;
import com.jambridge.collaboration.dto.NotificationResponse;
import com.jambridge.collaboration.dto.UnreadCountResponse;
import com.jambridge.collaboration.entity.Notification;
import com.jambridge.collaboration.entity.NotificationType;
import com.jambridge.collaboration.exception.ForbiddenOperationException;
import com.jambridge.collaboration.exception.ResourceNotFoundException;
import com.jambridge.collaboration.repository.NotificationRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional
    public Notification create(
            UUID recipientId,
            NotificationType type,
            String title,
            String message,
            String referenceType,
            UUID referenceId
    ) {
        return notificationRepository.save(new Notification(
                recipientId,
                type,
                title,
                message,
                referenceType,
                referenceId
        ));
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> listForRecipient(UUID recipientId, boolean unreadOnly) {
        List<Notification> notifications = unreadOnly
                ? notificationRepository.findByRecipientIdAndReadFalseOrderByCreatedAtDesc(recipientId)
                : notificationRepository.findByRecipientIdOrderByCreatedAtDesc(recipientId);
        return notifications.stream().map(NotificationService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public UnreadCountResponse countUnread(UUID recipientId) {
        return new UnreadCountResponse(notificationRepository.countByRecipientIdAndReadFalse(recipientId));
    }

    @Transactional
    public NotificationResponse markRead(UUID notificationId, UUID recipientId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        if (!notification.getRecipientId().equals(recipientId)) {
            throw new ForbiddenOperationException("You do not have permission to update this notification");
        }
        notification.markRead();
        return toResponse(notification);
    }

    @Transactional
    public MarkAllReadResponse markAllRead(UUID recipientId) {
        int updated = notificationRepository.markAllReadByRecipientId(recipientId);
        return new MarkAllReadResponse(updated);
    }

    public static NotificationResponse toResponse(Notification notification) {
        return new NotificationResponse(
                notification.getId(),
                notification.getType(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getReferenceType(),
                notification.getReferenceId(),
                notification.isRead(),
                notification.getCreatedAt()
        );
    }
}
