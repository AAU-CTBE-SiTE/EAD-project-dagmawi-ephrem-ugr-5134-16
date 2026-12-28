package com.jambridge.ai.dto;

import java.util.List;

/**
 * Full read-only AI discovery response containing strictly grounded backend matches,
 * factual explanations, refinement suggestions, and transparent fallback metadata.
 */
public record AiDiscoveryResponse(
        String originalQuery,
        String mode,
        boolean degraded,
        boolean readOnly,
        ExtractedSearchCriteria criteria,
        String extractionSource,
        String explanationSource,
        String model,
        String summary,
        List<MusicianMatch> musicianMatches,
        List<OpportunityMatch> opportunityMatches,
        long totalMusicians,
        long totalOpportunities,
        List<String> refinementSuggestions,
        List<String> warnings
) {
}
