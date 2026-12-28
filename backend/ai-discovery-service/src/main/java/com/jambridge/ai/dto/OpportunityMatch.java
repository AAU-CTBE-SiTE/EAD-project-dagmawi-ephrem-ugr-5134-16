package com.jambridge.ai.dto;

public record OpportunityMatch(
        OpportunityCandidate opportunity,
        String matchReason,
        String reasonSource
) {
}
