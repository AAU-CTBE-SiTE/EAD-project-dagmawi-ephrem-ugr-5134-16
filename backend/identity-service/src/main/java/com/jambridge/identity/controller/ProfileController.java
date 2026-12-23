package com.jambridge.identity.controller;

import com.jambridge.identity.dto.BatchProfileLookupRequest;
import com.jambridge.identity.dto.ProfileResponse;
import com.jambridge.identity.dto.ProfileSummaryResponse;
import com.jambridge.identity.dto.UpdateDiscoverabilityRequest;
import com.jambridge.identity.dto.UpsertProfileRequest;
import com.jambridge.identity.service.ProfileService;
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
@RequestMapping("/api/v1/profiles")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @PostMapping("/me")
    public ResponseEntity<ProfileResponse> createMyProfile(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpsertProfileRequest request
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.status(HttpStatus.CREATED).body(profileService.createMyProfile(userId, request));
    }

    @GetMapping("/me")
    public ResponseEntity<ProfileResponse> getMyProfile(@AuthenticationPrincipal Jwt jwt) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(profileService.getMyProfile(userId));
    }

    @PutMapping("/me")
    public ResponseEntity<ProfileResponse> updateMyProfile(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpsertProfileRequest request
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(profileService.updateMyProfile(userId, request));
    }

    @PatchMapping("/me/discoverability")
    public ResponseEntity<ProfileResponse> updateDiscoverability(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateDiscoverabilityRequest request
    ) {
        UUID userId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(profileService.updateDiscoverability(userId, request.discoverable()));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<ProfileResponse> getProfileByUserId(
            @PathVariable UUID userId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID requesterUserId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(profileService.getProfileByUserId(userId, requesterUserId));
    }

    @PostMapping("/batch")
    public ResponseEntity<List<ProfileSummaryResponse>> batchLookup(
            @Valid @RequestBody BatchProfileLookupRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID requesterUserId = UUID.fromString(jwt.getSubject());
        return ResponseEntity.ok(profileService.batchLookupProfiles(request.userIds(), requesterUserId));
    }
}
