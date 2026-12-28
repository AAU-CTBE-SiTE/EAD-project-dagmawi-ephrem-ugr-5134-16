package com.jambridge.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Read-only projection of {@code identity-service}'s public {@code ProfileResponse}.
 * Deliberately excludes private account fields (email, passwordHash).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MusicianCandidate(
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
