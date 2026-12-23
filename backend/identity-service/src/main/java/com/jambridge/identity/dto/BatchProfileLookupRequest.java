package com.jambridge.identity.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;

public record BatchProfileLookupRequest(
        @NotEmpty(message = "At least one userId is required")
        @Size(max = 100, message = "At most 100 userIds may be requested at once")
        Set<UUID> userIds
) {
}
