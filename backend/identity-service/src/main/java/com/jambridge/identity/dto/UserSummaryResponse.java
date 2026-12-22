package com.jambridge.identity.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record UserSummaryResponse(
        UUID id,
        String email,
        List<String> roles,
        Instant createdAt
) {
}
