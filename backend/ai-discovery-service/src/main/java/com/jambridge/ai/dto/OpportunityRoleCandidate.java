package com.jambridge.ai.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.UUID;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OpportunityRoleCandidate(
        UUID id,
        String musicalRole,
        int openPositions,
        int filledPositions,
        int remainingPositions
) {
}
