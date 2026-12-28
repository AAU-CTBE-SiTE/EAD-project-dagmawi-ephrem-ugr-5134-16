package com.jambridge.ai.controller;

import com.jambridge.ai.dto.BackendDiscoveryResults;
import com.jambridge.ai.dto.CriteriaSearchRequest;
import com.jambridge.ai.service.BackendDiscoveryService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Executes read-only backend discovery searches from validated criteria while forwarding
 * the authenticated caller's RS256 JWT downstream.
 */
@RestController
@RequestMapping("/api/v1/ai/discovery")
public class BackendDiscoveryController {

    private final BackendDiscoveryService discoveryService;

    public BackendDiscoveryController(BackendDiscoveryService discoveryService) {
        this.discoveryService = discoveryService;
    }

    @PostMapping("/search")
    public BackendDiscoveryResults search(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CriteriaSearchRequest request
    ) {
        return discoveryService.search(
                request.criteria(),
                jwt.getTokenValue(),
                request.limit()
        );
    }
}
