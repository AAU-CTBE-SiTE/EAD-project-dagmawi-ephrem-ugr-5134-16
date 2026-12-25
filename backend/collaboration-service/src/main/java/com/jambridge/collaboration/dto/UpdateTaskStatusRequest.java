package com.jambridge.collaboration.dto;

import com.jambridge.collaboration.entity.TaskStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateTaskStatusRequest(
        @NotNull(message = "Target task status is required")
        TaskStatus status
) {
}
