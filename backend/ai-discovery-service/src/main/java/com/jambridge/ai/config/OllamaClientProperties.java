package com.jambridge.ai.config;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Externalized timeout and health-check settings for the Ollama client.
 * Connection URL and model options stay in Spring AI's standard {@code spring.ai.ollama.*} properties.
 */
@Validated
@ConfigurationProperties(prefix = "jambridge.ai.ollama")
public record OllamaClientProperties(
        @NotNull @DefaultValue("5s") Duration connectTimeout,
        @NotNull @DefaultValue("20s") Duration readTimeout,
        @NotNull @DefaultValue("3s") Duration healthTimeout,
        @DefaultValue("true") boolean healthCheckEnabled
) {
}
