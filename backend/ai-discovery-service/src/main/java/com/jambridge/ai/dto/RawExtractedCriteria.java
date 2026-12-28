package com.jambridge.ai.dto;

import java.util.List;

/**
 * Intermediate LLM output schema using strings for enum-like fields so minor casing or phrasing
 * variations from small local models (e.g. qwen2.5:3b) can be normalized instead of crashing JSON parsing.
 */
public record RawExtractedCriteria(
        String target,
        String q,
        List<String> roles,
        List<String> genres,
        List<String> skills,
        String experienceLevel,
        String collaborationMode,
        String city,
        String country,
        Boolean onlyAvailableRoles,
        List<String> assumptions
) {
}
