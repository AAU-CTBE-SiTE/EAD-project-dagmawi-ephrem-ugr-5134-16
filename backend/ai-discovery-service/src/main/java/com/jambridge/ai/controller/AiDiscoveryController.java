package com.jambridge.ai.controller;

import com.jambridge.ai.dto.AiDiscoveryResponse;
import com.jambridge.ai.dto.DiscoverRequest;
import com.jambridge.ai.service.AiDiscoveryAssistantService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Primary read-only AI discovery assistant endpoint combining criteria extraction,
 * JWT-forwarded backend searches, grounded explanations, refinement tips, and fallback.
 */
@RestController
@RequestMapping("/api/v1/ai")
public class AiDiscoveryController {

    private final AiDiscoveryAssistantService assistantService;

    public AiDiscoveryController(AiDiscoveryAssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @PostMapping("/discover")
    public AiDiscoveryResponse discover(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody DiscoverRequest request
    ) {
        return assistantService.discover(
                request.query(),
                jwt.getTokenValue(),
                request.limit()
        );
    }
}
