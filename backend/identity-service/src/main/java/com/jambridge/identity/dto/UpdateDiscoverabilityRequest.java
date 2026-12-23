package com.jambridge.identity.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateDiscoverabilityRequest(
        @NotNull(message = "discoverable flag is required")
        Boolean discoverable
) {
}
