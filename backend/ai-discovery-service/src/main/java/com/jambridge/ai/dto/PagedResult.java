package com.jambridge.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/**
 * Mirrors the pagination envelope returned by both {@code identity-service}
 * and {@code collaboration-service}.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PagedResult<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext,
        boolean hasPrevious
) {
    public List<T> safeContent() {
        return content == null ? List.of() : content;
    }
}
