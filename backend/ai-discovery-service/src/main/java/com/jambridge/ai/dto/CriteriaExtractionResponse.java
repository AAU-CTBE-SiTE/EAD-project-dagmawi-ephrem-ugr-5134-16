package com.jambridge.ai.dto;

import java.util.List;

public record CriteriaExtractionResponse(
        String originalQuery,
        ExtractedSearchCriteria criteria,
        String model,
        String extractionSource,
        List<String> warnings
) {
}
