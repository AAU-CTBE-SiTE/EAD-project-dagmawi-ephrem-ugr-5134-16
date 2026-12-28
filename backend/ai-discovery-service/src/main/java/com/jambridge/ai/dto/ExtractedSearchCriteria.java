package com.jambridge.ai.dto;

import java.util.List;

/**
 * Validated, normalized structured discovery criteria aligned with both
 * {@code identity-service} ({@code GET /api/v1/musicians}) and
 * {@code collaboration-service} ({@code GET /api/v1/opportunities}).
 */
public record ExtractedSearchCriteria(
        DiscoveryTarget target,
        String q,
        List<String> roles,
        List<String> genres,
        List<String> skills,
        ExperienceLevel experienceLevel,
        CollaborationMode collaborationMode,
        String city,
        String country,
        Boolean onlyAvailableRoles,
        List<String> assumptions
) {
    public boolean searchesMusicians() {
        return target == DiscoveryTarget.MUSICIANS || target == DiscoveryTarget.BOTH;
    }

    public boolean searchesOpportunities() {
        return target == DiscoveryTarget.OPPORTUNITIES || target == DiscoveryTarget.BOTH;
    }

    /**
     * {@code collaboration-service} accepts a single {@code genre} query parameter,
     * whereas {@code identity-service} accepts a list.
     */
    public String primaryGenre() {
        return genres == null || genres.isEmpty() ? null : genres.getFirst();
    }
}
