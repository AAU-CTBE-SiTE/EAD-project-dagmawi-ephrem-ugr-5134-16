package com.jambridge.collaboration.dto;

import com.jambridge.collaboration.entity.CollaborationMode;
import com.jambridge.collaboration.entity.ExperienceLevel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public record UpsertOpportunityRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 160, message = "Title must be at most 160 characters")
        String title,

        @Size(max = 3000, message = "Description must be at most 3000 characters")
        String description,

        @Size(max = 80, message = "Genre must be at most 80 characters")
        String genre,

        @NotNull(message = "Experience level is required")
        ExperienceLevel experienceLevel,

        @NotNull(message = "Collaboration mode is required")
        CollaborationMode collaborationMode,

        @Size(max = 120, message = "City must be at most 120 characters")
        String city,

        @Size(max = 120, message = "Country must be at most 120 characters")
        String country,

        Instant deadline,

        @NotEmpty(message = "At least one role requirement is required")
        @Size(max = 15, message = "At most 15 role requirements are allowed")
        List<@Valid RoleRequirementRequest> roleRequirements
) {
}
