package com.jambridge.ai.dto;

import java.util.List;

/**
 * Intermediate JSON schema returned by the LLM for grounded explanations and refinements.
 * Uses plain strings for IDs so invalid/hallucinated IDs can be safely filtered out.
 */
public record GroundedExplanationPayload(
        String summary,
        List<ItemReason> musicianReasons,
        List<ItemReason> opportunityReasons,
        List<String> refinementSuggestions
) {
    public record ItemReason(String id, String reason) {
    }
}
