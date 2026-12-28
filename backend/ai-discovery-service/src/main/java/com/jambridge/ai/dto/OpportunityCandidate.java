package com.jambridge.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Read-only projection of {@code collaboration-service}'s {@code OpportunityResponse}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OpportunityCandidate(
        UUID id,
        UUID creatorId,
        String title,
        String description,
        String genre,
        ExperienceLevel experienceLevel,
        CollaborationMode collaborationMode,
        String city,
        String country,
        String status,
        boolean expired,
        Instant deadline,
        int totalOpenPositions,
        int totalFilledPositions,
        int remainingPositions,
        List<OpportunityRoleCandidate> roleRequirements,
        Instant createdAt,
        Instant updatedAt
) {
}
