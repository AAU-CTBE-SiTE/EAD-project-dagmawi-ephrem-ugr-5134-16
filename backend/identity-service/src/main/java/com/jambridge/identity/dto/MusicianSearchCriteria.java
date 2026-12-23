package com.jambridge.identity.dto;

import com.jambridge.identity.entity.CollaborationMode;
import com.jambridge.identity.entity.ExperienceLevel;
import java.util.List;

public record MusicianSearchCriteria(
        String query,
        List<String> roles,
        List<String> genres,
        List<String> skills,
        ExperienceLevel experienceLevel,
        CollaborationMode collaborationMode,
        String city,
        String country
) {
}
