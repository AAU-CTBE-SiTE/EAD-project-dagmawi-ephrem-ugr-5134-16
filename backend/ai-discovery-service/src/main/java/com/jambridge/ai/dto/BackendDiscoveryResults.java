package com.jambridge.ai.dto;

import java.util.List;

public record BackendDiscoveryResults(
        List<MusicianCandidate> musicians,
        long totalMusicians,
        List<OpportunityCandidate> opportunities,
        long totalOpportunities,
        List<String> sourceWarnings
) {
}
