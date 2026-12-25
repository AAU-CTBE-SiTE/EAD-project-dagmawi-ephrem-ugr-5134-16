package com.jambridge.collaboration.dto;

import com.jambridge.collaboration.entity.ProjectStatus;
import com.jambridge.collaboration.entity.ProjectVisibility;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProjectResponse(
        UUID id,
        UUID opportunityId,
        UUID ownerId,
        String title,
        String description,
        ProjectVisibility visibility,
        ProjectStatus status,
        List<ProjectMemberResponse> members,
        long taskCount,
        long completedTaskCount,
        Instant createdAt,
        Instant updatedAt
) {
}
