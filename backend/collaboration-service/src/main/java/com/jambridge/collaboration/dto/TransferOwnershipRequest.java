package com.jambridge.collaboration.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record TransferOwnershipRequest(
        @NotNull(message = "New owner userId is required")
        UUID newOwnerUserId
) {
}
