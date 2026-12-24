package com.jambridge.collaboration.dto;

import com.jambridge.collaboration.entity.OpportunityStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateOpportunityStatusRequest(
        @NotNull(message = "Target status is required")
        OpportunityStatus status
) {
}
