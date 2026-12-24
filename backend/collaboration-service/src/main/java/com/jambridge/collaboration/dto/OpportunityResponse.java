package com.jambridge.collaboration.dto;

import com.jambridge.collaboration.entity.CollaborationMode;
import com.jambridge.collaboration.entity.ExperienceLevel;
import com.jambridge.collaboration.entity.OpportunityStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OpportunityResponse(
        UUID id,
        UUID creatorId,
        String title,
        String description,
        String genre,
        ExperienceLevel experienceLevel,
        CollaborationMode collaborationMode,
        String city,
        String country,
        OpportunityStatus status,
        boolean expired,
        Instant deadline,
        int totalOpenPositions,
        int totalFilledPositions,
        int remainingPositions,
        List<RoleRequirementResponse> roleRequirements,
        Instant createdAt,
        Instant updatedAt
) {
}
