package com.jambridge.ai.health;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.boot.actuate.health.Status;
import org.springframework.stereotype.Component;

/**
 * Exposes Ollama readiness via Actuator without failing overall service liveness.
 * <p>
 * When optional Ollama is offline or missing the configured model, status is reported as
 * {@code DEGRADED} (ordered after {@code UP} in {@code management.endpoint.health.status.order})
 * so {@code /actuator/health} remains {@code UP} while {@code /actuator/health/ai} exposes
 * exact AI readiness.
 */
@Component("ollama")
public class OllamaHealthIndicator implements HealthIndicator {

    public static final Status STATUS_DEGRADED = new Status("DEGRADED");

    private final OllamaStatusService statusService;

    public OllamaHealthIndicator(OllamaStatusService statusService) {
        this.statusService = statusService;
    }

    @Override
    public Health health() {
        OllamaStatus status = statusService.checkStatus();
        Health.Builder builder = status.isOperational()
                ? Health.up()
                : Health.status(STATUS_DEGRADED);

        return builder
                .withDetail("enabled", status.enabled())
                .withDetail("reachable", status.reachable())
                .withDetail("baseUrl", status.baseUrl())
                .withDetail("model", status.model())
                .withDetail("modelAvailable", status.modelAvailable())
                .withDetail("mode", status.mode())
                .withDetail("modelsCount", status.availableModels().size())
                .withDetail("message", status.message())
                .build();
    }
}
