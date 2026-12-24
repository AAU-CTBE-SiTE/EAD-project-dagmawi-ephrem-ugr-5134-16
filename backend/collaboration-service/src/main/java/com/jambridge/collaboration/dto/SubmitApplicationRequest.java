package com.jambridge.collaboration.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record SubmitApplicationRequest(
        @NotNull(message = "Role requirement ID is required")
        UUID roleRequirementId,

        @Size(max = 2000, message = "Application message must be at most 2000 characters")
        String message
) {
}
