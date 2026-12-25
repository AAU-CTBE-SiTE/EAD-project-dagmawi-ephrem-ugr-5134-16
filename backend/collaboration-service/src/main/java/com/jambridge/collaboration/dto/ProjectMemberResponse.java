package com.jambridge.collaboration.dto;

import com.jambridge.collaboration.entity.ProjectMemberRole;
import java.time.Instant;
import java.util.UUID;

public record ProjectMemberResponse(
        UUID id,
        UUID userId,
        ProjectMemberRole memberRole,
        String musicalRole,
        Instant joinedAt
) {
}
