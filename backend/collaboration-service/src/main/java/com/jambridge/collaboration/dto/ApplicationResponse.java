package com.jambridge.collaboration.dto;

import com.jambridge.collaboration.entity.ApplicationStatus;
import java.time.Instant;
import java.util.UUID;

public record ApplicationResponse(
        UUID id,
        UUID opportunityId,
        String opportunityTitle,
        UUID roleRequirementId,
        String musicalRole,
        UUID applicantId,
        String message,
        ApplicationStatus status,
        UUID decidedBy,
        Instant decidedAt,
        Instant createdAt,
        Instant updatedAt
) {
}
