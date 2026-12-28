package com.jambridge.ai.health;

import java.time.Instant;
import java.util.List;

/**
 * Snapshot describing whether the configured Ollama instance and model are reachable.
 */
public record OllamaStatus(
        boolean enabled,
        boolean reachable,
        String baseUrl,
        String model,
        boolean modelAvailable,
        List<String> availableModels,
        String mode,
        Instant checkedAt,
        String message
) {
    public boolean isOperational() {
        return enabled && reachable && modelAvailable;
    }
}
