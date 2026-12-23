package com.jambridge.identity.dto;

import com.jambridge.identity.entity.CollaborationMode;
import com.jambridge.identity.entity.ExperienceLevel;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProfileResponse(
        UUID id,
        UUID userId,
        String displayName,
        String bio,
        ExperienceLevel experienceLevel,
        CollaborationMode collaborationMode,
        String city,
        String country,
        boolean discoverable,
        List<String> musicalRoles,
        List<String> genres,
        List<String> skills,
        Instant createdAt,
        Instant updatedAt
) {
}
