package com.jambridge.collaboration.dto;

import com.jambridge.collaboration.entity.TaskStatus;
import java.time.Instant;
import java.util.UUID;

public record ProjectTaskResponse(
        UUID id,
        UUID projectId,
        String title,
        String description,
        TaskStatus status,
        UUID assigneeId,
        UUID createdBy,
        Instant createdAt,
        Instant updatedAt
) {
}
