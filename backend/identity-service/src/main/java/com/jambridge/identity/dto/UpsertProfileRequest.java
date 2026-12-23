package com.jambridge.identity.dto;

import com.jambridge.identity.entity.CollaborationMode;
import com.jambridge.identity.entity.ExperienceLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;

public record UpsertProfileRequest(
        @NotBlank(message = "Display name is required")
        @Size(max = 120, message = "Display name must be at most 120 characters")
        String displayName,

        @Size(max = 2000, message = "Bio must be at most 2000 characters")
        String bio,

        @NotNull(message = "Experience level is required")
        ExperienceLevel experienceLevel,

        @NotNull(message = "Collaboration mode is required")
        CollaborationMode collaborationMode,

        @Size(max = 120, message = "City must be at most 120 characters")
        String city,

        @Size(max = 120, message = "Country must be at most 120 characters")
        String country,

        Boolean discoverable,

        @NotEmpty(message = "At least one musical role is required")
        @Size(max = 15, message = "At most 15 musical roles are allowed")
        Set<@NotBlank(message = "Musical role cannot be blank") @Size(max = 80) String> musicalRoles,

        @Size(max = 20, message = "At most 20 genres are allowed")
        Set<@NotBlank(message = "Genre cannot be blank") @Size(max = 80) String> genres,

        @Size(max = 30, message = "At most 30 skills are allowed")
        Set<@NotBlank(message = "Skill cannot be blank") @Size(max = 100) String> skills
) {
}
