package com.jambridge.ai.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CriteriaSearchRequest(
        @NotNull(message = "criteria is required")
        ExtractedSearchCriteria criteria,
        @Min(1) @Max(20)
        Integer limit
) {
}
