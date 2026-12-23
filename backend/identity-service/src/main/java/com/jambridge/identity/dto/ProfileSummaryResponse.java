package com.jambridge.identity.dto;

import com.jambridge.identity.entity.CollaborationMode;
import com.jambridge.identity.entity.ExperienceLevel;
import java.util.List;
import java.util.UUID;

public record ProfileSummaryResponse(
        UUID userId,
        String displayName,
        ExperienceLevel experienceLevel,
        CollaborationMode collaborationMode,
        String city,
        String country,
        List<String> musicalRoles,
        boolean discoverable
) {
}
