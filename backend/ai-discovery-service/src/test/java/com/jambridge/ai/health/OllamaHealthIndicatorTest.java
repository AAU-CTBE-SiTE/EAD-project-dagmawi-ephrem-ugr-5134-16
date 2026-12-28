package com.jambridge.ai.health;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.Status;

class OllamaHealthIndicatorTest {

    @Test
    void reportsUpWhenOllamaAndModelAreOperational() {
        OllamaStatusService statusService = mock(OllamaStatusService.class);
        when(statusService.checkStatus()).thenReturn(new OllamaStatus(
                true, true, "http://localhost:11434", "qwen2.5:3b",
                true, List.of("qwen2.5:3b"), "AI", Instant.now(), "ready"
        ));

        Health health = new OllamaHealthIndicator(statusService).health();

        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails())
                .containsEntry("reachable", true)
                .containsEntry("modelAvailable", true)
                .containsEntry("mode", "AI")
                .containsEntry("modelsCount", 1);
    }

    @Test
    void reportsDegradedWhenOllamaIsUnavailable() {
        OllamaStatusService statusService = mock(OllamaStatusService.class);
        when(statusService.checkStatus()).thenReturn(new OllamaStatus(
                true, false, "http://localhost:11434", "qwen2.5:3b",
                false, List.of(), "FALLBACK", Instant.now(), "Ollama is unreachable"
        ));

        Health health = new OllamaHealthIndicator(statusService).health();

        assertThat(health.getStatus()).isEqualTo(OllamaHealthIndicator.STATUS_DEGRADED);
        assertThat(health.getDetails())
                .containsEntry("reachable", false)
                .containsEntry("mode", "FALLBACK");
    }
}
