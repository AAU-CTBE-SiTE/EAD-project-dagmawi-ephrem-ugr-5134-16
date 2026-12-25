package com.jambridge.collaboration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jambridge.collaboration.entity.Notification;
import com.jambridge.collaboration.entity.NotificationType;
import com.jambridge.collaboration.exception.ForbiddenOperationException;
import com.jambridge.collaboration.exception.ResourceNotFoundException;
import com.jambridge.collaboration.repository.NotificationRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private NotificationService notificationService;

    @Test
    void listForRecipientRoutesUnreadFilterCorrectly() {
        UUID recipient = UUID.randomUUID();
        when(notificationRepository.findByRecipientIdAndReadFalseOrderByCreatedAtDesc(recipient))
                .thenReturn(List.of());
        when(notificationRepository.findByRecipientIdOrderByCreatedAtDesc(recipient))
                .thenReturn(List.of());

        notificationService.listForRecipient(recipient, true);
        verify(notificationRepository).findByRecipientIdAndReadFalseOrderByCreatedAtDesc(recipient);

        notificationService.listForRecipient(recipient, false);
        verify(notificationRepository).findByRecipientIdOrderByCreatedAtDesc(recipient);
    }

    @Test
    void markReadThrowsNotFoundAndForbiddenAppropriately() {
        UUID missingId = UUID.randomUUID();
        UUID recipient = UUID.randomUUID();
        UUID stranger = UUID.randomUUID();

        when(notificationRepository.findById(missingId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> notificationService.markRead(missingId, recipient))
                .isInstanceOf(ResourceNotFoundException.class);

        Notification note = new Notification(
                recipient,
                NotificationType.TASK_ASSIGNED,
                "Assigned",
                "Check your tasks",
                "TASK",
                UUID.randomUUID()
        );
        UUID noteId = UUID.randomUUID();
        when(notificationRepository.findById(noteId)).thenReturn(Optional.of(note));

        assertThatThrownBy(() -> notificationService.markRead(noteId, stranger))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void markAllReadReturnsUpdatedCount() {
        UUID recipient = UUID.randomUUID();
        when(notificationRepository.markAllReadByRecipientId(recipient)).thenReturn(5);

        assertThat(notificationService.markAllRead(recipient).markedRead()).isEqualTo(5);
    }
}
