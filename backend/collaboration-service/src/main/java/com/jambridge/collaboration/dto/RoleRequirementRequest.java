package com.jambridge.collaboration.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RoleRequirementRequest(
        @NotBlank(message = "Musical role is required")
        @Size(max = 80, message = "Musical role must be at most 80 characters")
        String musicalRole,

        @Min(value = 1, message = "Open positions must be at least 1")
        @Max(value = 50, message = "Open positions must be at most 50")
        int openPositions
) {
}
