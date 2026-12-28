package com.jambridge.ai.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body for the full read-only AI discovery assistant endpoint.
 */
public record DiscoverRequest(
        @NotBlank(message = "query is required")
        @Size(min = 2, max = 500, message = "query must be between 2 and 500 characters")
        String query,
        @Min(1) @Max(20)
        Integer limit
) {
    public DiscoverRequest {
        if (query != null) {
            query = query.trim();
        }
    }
}
