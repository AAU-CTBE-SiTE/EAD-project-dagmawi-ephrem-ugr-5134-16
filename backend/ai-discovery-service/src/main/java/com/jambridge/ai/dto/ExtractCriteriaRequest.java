package com.jambridge.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body for converting a natural-language discovery query into structured search filters.
 */
public record ExtractCriteriaRequest(
        @NotBlank(message = "query is required")
        @Size(min = 2, max = 500, message = "query must be between 2 and 500 characters")
        String query
) {
    public ExtractCriteriaRequest {
        if (query != null) {
            query = query.trim();
        }
    }
}
