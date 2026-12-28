package com.jambridge.ai.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Externalized settings for read-only HTTP clients calling {@code identity-service}
 * and {@code collaboration-service}.
 */
@Validated
@ConfigurationProperties(prefix = "jambridge.clients")
public record BackendClientProperties(
        @NotBlank @DefaultValue("http://identity-service") String identityServiceUrl,
        @NotBlank @DefaultValue("http://collaboration-service") String collaborationServiceUrl,
        @DefaultValue("true") boolean useLoadBalancer,
        @NotNull @DefaultValue("3s") Duration connectTimeout,
        @NotNull @DefaultValue("5s") Duration readTimeout,
        @Min(1) @Max(50) @DefaultValue("10") int maxResultsPerSource
) {
}
