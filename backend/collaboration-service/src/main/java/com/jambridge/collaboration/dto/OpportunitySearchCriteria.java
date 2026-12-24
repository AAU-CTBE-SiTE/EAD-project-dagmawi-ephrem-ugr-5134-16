package com.jambridge.collaboration.dto;

import com.jambridge.collaboration.entity.CollaborationMode;
import com.jambridge.collaboration.entity.ExperienceLevel;
import com.jambridge.collaboration.entity.OpportunityStatus;
import java.util.List;

public record OpportunitySearchCriteria(
        String query,
        List<String> roles,
        String genre,
        ExperienceLevel experienceLevel,
        CollaborationMode collaborationMode,
        String city,
        String country,
        OpportunityStatus status,
        boolean onlyAvailableRoles
) {
}
