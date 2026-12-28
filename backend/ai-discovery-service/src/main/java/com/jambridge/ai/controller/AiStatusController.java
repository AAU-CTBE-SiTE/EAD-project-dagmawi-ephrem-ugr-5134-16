package com.jambridge.ai.controller;

import com.jambridge.ai.health.OllamaStatus;
import com.jambridge.ai.health.OllamaStatusService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only AI readiness endpoint used by the frontend and operators to check whether
 * live Ollama inference is active or the service will operate in fallback mode.
 */
@RestController
@RequestMapping("/api/v1/ai")
public class AiStatusController {

    private final OllamaStatusService ollamaStatusService;

    public AiStatusController(OllamaStatusService ollamaStatusService) {
        this.ollamaStatusService = ollamaStatusService;
    }

    @GetMapping("/status")
    public OllamaStatus getStatus() {
        return ollamaStatusService.checkStatus();
    }
}
