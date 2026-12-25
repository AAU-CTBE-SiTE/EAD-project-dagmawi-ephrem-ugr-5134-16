package com.jambridge.collaboration.dto;

import com.jambridge.collaboration.entity.ProjectStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateProjectStatusRequest(
        @NotNull(message = "Target project status is required")
        ProjectStatus status
) {
}
