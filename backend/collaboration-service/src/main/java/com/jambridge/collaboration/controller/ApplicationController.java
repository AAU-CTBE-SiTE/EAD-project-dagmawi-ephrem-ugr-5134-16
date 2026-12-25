package com.jambridge.collaboration.controller;

import com.jambridge.collaboration.dto.ApplicationDecisionResponse;
import com.jambridge.collaboration.dto.ApplicationResponse;
import com.jambridge.collaboration.dto.SubmitApplicationRequest;
import com.jambridge.collaboration.service.ApplicationService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ApplicationController {

    private final ApplicationService applicationService;

    public ApplicationController(ApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PostMapping("/api/v1/opportunities/{opportunityId}/applications")
    public ResponseEntity<ApplicationResponse> submitApplication(
            @PathVariable UUID opportunityId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody SubmitApplicationRequest request
    ) {
        UUID applicantId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(applicationService.submitApplication(opportunityId, applicantId, request));
    }

    @GetMapping("/api/v1/opportunities/{opportunityId}/applications")
    public ResponseEntity<List<ApplicationResponse>> listForOpportunity(
            @PathVariable UUID opportunityId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID requesterId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(applicationService.listApplicationsForOpportunity(opportunityId, requesterId));
    }

    @GetMapping("/api/v1/applications/mine")
    public ResponseEntity<List<ApplicationResponse>> listMyApplications(@AuthenticationPrincipal Jwt jwt) {
        UUID applicantId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(applicationService.listMyApplications(applicantId));
    }

    @GetMapping("/api/v1/applications/{applicationId}")
    public ResponseEntity<ApplicationResponse> getApplication(
            @PathVariable UUID applicationId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID requesterId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(applicationService.getApplicationById(applicationId, requesterId));
    }

    @PostMapping("/api/v1/applications/{applicationId}/withdraw")
    public ResponseEntity<ApplicationResponse> withdrawApplication(
            @PathVariable UUID applicationId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID requesterId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(applicationService.withdrawApplication(applicationId, requesterId));
    }

    @PostMapping("/api/v1/applications/{applicationId}/accept")
    public ResponseEntity<ApplicationDecisionResponse> acceptApplication(
            @PathVariable UUID applicationId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID ownerId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(applicationService.acceptApplication(applicationId, ownerId));
    }

    @PostMapping("/api/v1/applications/{applicationId}/reject")
    public ResponseEntity<ApplicationDecisionResponse> rejectApplication(
            @PathVariable UUID applicationId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID ownerId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(applicationService.rejectApplication(applicationId, ownerId));
    }
}
