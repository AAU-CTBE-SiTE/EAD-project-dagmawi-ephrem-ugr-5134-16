package com.jambridge.collaboration.controller;

import com.jambridge.collaboration.dto.OpportunityResponse;
import com.jambridge.collaboration.dto.UpdateOpportunityStatusRequest;
import com.jambridge.collaboration.dto.UpsertOpportunityRequest;
import com.jambridge.collaboration.service.OpportunityService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/opportunities")
public class OpportunityController {

    private final OpportunityService opportunityService;

    public OpportunityController(OpportunityService opportunityService) {
        this.opportunityService = opportunityService;
    }

    @PostMapping
    public ResponseEntity<OpportunityResponse> createOpportunity(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpsertOpportunityRequest request
    ) {
        UUID creatorId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(opportunityService.createOpportunity(creatorId, request));
    }

    @GetMapping("/mine")
    public ResponseEntity<List<OpportunityResponse>> listMyOpportunities(@AuthenticationPrincipal Jwt jwt) {
        UUID creatorId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(opportunityService.listMyOpportunities(creatorId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<OpportunityResponse> getOpportunity(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID requesterId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(opportunityService.getOpportunityById(id, requesterId));
    }

    @PutMapping("/{id}")
    public ResponseEntity<OpportunityResponse> updateOpportunity(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpsertOpportunityRequest request
    ) {
        UUID requesterId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(opportunityService.updateOpportunity(id, requesterId, request));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<OpportunityResponse> updateStatus(
            @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateOpportunityStatusRequest request
    ) {
        UUID requesterId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(opportunityService.updateStatus(id, requesterId, request.status()));
    }
}
