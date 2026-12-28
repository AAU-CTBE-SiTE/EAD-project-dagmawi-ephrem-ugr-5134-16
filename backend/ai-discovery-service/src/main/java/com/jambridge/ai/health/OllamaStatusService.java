package com.jambridge.ai.health;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.jambridge.ai.config.OllamaClientProperties;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Performs lightweight, short-timeout readiness probes against Ollama's {@code /api/tags} endpoint
 * without pulling models or throwing when Ollama is offline.
 */
@Service
public class OllamaStatusService {

    private static final Logger log = LoggerFactory.getLogger(OllamaStatusService.class);

    private final RestClient healthRestClient;
    private final OllamaClientProperties properties;
    private final String baseUrl;
    private final String configuredModel;

    public OllamaStatusService(
            @Qualifier("ollamaHealthRestClient") RestClient healthRestClient,
            OllamaClientProperties properties,
            @Value("${spring.ai.ollama.base-url:http://localhost:11434}") String baseUrl,
            @Value("${spring.ai.ollama.chat.options.model:qwen2.5:3b}") String configuredModel
    ) {
        this.healthRestClient = healthRestClient;
        this.properties = properties;
        this.baseUrl = baseUrl;
        this.configuredModel = configuredModel;
    }

    public OllamaStatus checkStatus() {
        Instant now = Instant.now();
        if (!properties.healthCheckEnabled()) {
            return new OllamaStatus(
                    false,
                    false,
                    baseUrl,
                    configuredModel,
                    false,
                    List.of(),
                    "FALLBACK",
                    now,
                    "Ollama health check is disabled by configuration"
            );
        }

        try {
            TagsResponse response = healthRestClient.get()
                    .uri("/api/tags")
                    .retrieve()
                    .body(TagsResponse.class);

            List<String> models = response == null || response.models() == null
                    ? List.of()
                    : response.models().stream()
                    .map(ModelEntry::name)
                    .filter(name -> name != null && !name.isBlank())
                    .toList();

            boolean modelAvailable = isModelPresent(models, configuredModel);
            String mode = modelAvailable ? "AI" : "FALLBACK";
            String message = modelAvailable
                    ? "Ollama is reachable and configured model is available"
                    : "Ollama is reachable, but model '" + configuredModel + "' is not pulled locally";

            return new OllamaStatus(
                    true,
                    true,
                    baseUrl,
                    configuredModel,
                    modelAvailable,
                    models,
                    mode,
                    now,
                    message
            );
        } catch (RestClientException ex) {
            log.debug("Ollama health probe failed against {}: {}", baseUrl, ex.getMessage());
            return new OllamaStatus(
                    true,
                    false,
                    baseUrl,
                    configuredModel,
                    false,
                    List.of(),
                    "FALLBACK",
                    now,
                    "Ollama is unreachable: " + summarizeFailure(ex)
            );
        }
    }

    private boolean isModelPresent(List<String> availableModels, String targetModel) {
        if (targetModel == null || targetModel.isBlank()) {
            return false;
        }
        String normalizedTarget = normalizeModelName(targetModel);
        return availableModels.stream()
                .map(this::normalizeModelName)
                .anyMatch(normalizedTarget::equals);
    }

    private String normalizeModelName(String name) {
        String trimmed = name.trim().toLowerCase(Locale.ROOT);
        // Ollama omits ":latest" in some tags while users may configure either form.
        return trimmed.contains(":") ? trimmed : trimmed + ":latest";
    }

    private String summarizeFailure(RestClientException ex) {
        String msg = ex.getMessage();
        if (msg == null || msg.isBlank()) {
            return ex.getClass().getSimpleName();
        }
        return msg.length() > 160 ? msg.substring(0, 160) + "..." : msg;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TagsResponse(List<ModelEntry> models) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ModelEntry(String name) {
    }
}
