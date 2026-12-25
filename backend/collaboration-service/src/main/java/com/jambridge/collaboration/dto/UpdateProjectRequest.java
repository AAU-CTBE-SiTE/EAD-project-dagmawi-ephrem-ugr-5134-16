package com.jambridge.collaboration.dto;

import com.jambridge.collaboration.entity.ProjectVisibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateProjectRequest(
        @NotBlank(message = "Project title is required")
        @Size(max = 160, message = "Project title must be at most 160 characters")
        String title,

        @Size(max = 3000, message = "Project description must be at most 3000 characters")
        String description,

        @NotNull(message = "Project visibility is required")
        ProjectVisibility visibility
) {
}
