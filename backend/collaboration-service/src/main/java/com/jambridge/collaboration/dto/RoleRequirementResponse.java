package com.jambridge.collaboration.dto;

import java.util.UUID;

public record RoleRequirementResponse(
        UUID id,
        String musicalRole,
        int openPositions,
        int filledPositions,
        int remainingPositions
) {
}
