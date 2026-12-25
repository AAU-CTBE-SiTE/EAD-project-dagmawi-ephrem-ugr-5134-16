package com.jambridge.collaboration.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record UpsertTaskRequest(
        @NotBlank(message = "Task title is required")
        @Size(max = 180, message = "Task title must be at most 180 characters")
        String title,

        @Size(max = 2000, message = "Task description must be at most 2000 characters")
        String description,

        UUID assigneeId
) {
}
