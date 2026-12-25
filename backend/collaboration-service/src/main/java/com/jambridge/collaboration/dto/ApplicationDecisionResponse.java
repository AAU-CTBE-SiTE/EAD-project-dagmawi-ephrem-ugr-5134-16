package com.jambridge.collaboration.dto;

import com.jambridge.collaboration.entity.OpportunityStatus;
import java.util.UUID;

public record ApplicationDecisionResponse(
        ApplicationResponse application,
        UUID projectId,
        boolean projectCreated,
        OpportunityStatus opportunityStatus
) {
}
