package com.jambridge.ai.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jambridge.ai.dto.BackendDiscoveryResults;
import com.jambridge.ai.dto.ExtractedSearchCriteria;
import com.jambridge.ai.dto.GroundedExplanationPayload;
import com.jambridge.ai.dto.MusicianCandidate;
import com.jambridge.ai.dto.MusicianMatch;
import com.jambridge.ai.dto.OpportunityCandidate;
import com.jambridge.ai.dto.OpportunityMatch;
import com.jambridge.ai.exception.AiProviderUnavailableException;
import com.jambridge.ai.exception.InvalidExtractionOutputException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

/**
 * Uses Ollama to explain strictly grounded backend discovery records and suggest refinements.
 * <p>
 * Every explanation ID returned by the LLM is verified against the actual returned backend
 * UUIDs; hallucinated IDs are discarded and missing records receive factual fallback reasons.
 */
@Service
public class GroundedExplanationService {

    private static final Logger log = LoggerFactory.getLogger(GroundedExplanationService.class);
    private static final Pattern CODE_FENCE_PATTERN = Pattern.compile(
            "^\\s*```(?:json)?\\s*(.*?)\\s*```\\s*$",
            Pattern.DOTALL | Pattern.CASE_INSENSITIVE
    );

    private final SpringAiPromptExecutor promptExecutor;
    private final GroundedFallbackResponder fallbackResponder;
    private final ObjectMapper objectMapper;
    private final Resource systemPromptResource;
    private final Resource userPromptResource;
    private final BeanOutputConverter<GroundedExplanationPayload> outputConverter;

    public GroundedExplanationService(
            SpringAiPromptExecutor promptExecutor,
            GroundedFallbackResponder fallbackResponder,
            ObjectMapper objectMapper,
            @Value("classpath:prompts/grounded-explanation-system.st") Resource systemPromptResource,
            @Value("classpath:prompts/grounded-explanation-user.st") Resource userPromptResource
    ) {
        this.promptExecutor = promptExecutor;
        this.fallbackResponder = fallbackResponder;
        this.objectMapper = objectMapper;
        this.systemPromptResource = systemPromptResource;
        this.userPromptResource = userPromptResource;
        this.outputConverter = new BeanOutputConverter<>(GroundedExplanationPayload.class);
    }

    public GroundedNarrative generate(
            String query,
            ExtractedSearchCriteria criteria,
            BackendDiscoveryResults results
    ) {
        String systemPrompt = new PromptTemplate(systemPromptResource)
                .render(Map.of("format", outputConverter.getFormat()));
        String userPrompt = new PromptTemplate(userPromptResource)
                .render(Map.of(
                        "query", query == null ? "" : query.trim(),
                        "criteriaJson", toCompactJson(criteria),
                        "resultsJson", toCompactJson(buildGroundingContext(results))
                ));

        String rawOutput = invokeModel(systemPrompt, userPrompt);
        GroundedExplanationPayload payload = parsePayload(rawOutput);

        List<String> warnings = new ArrayList<>();
        Set<UUID> validMusicianIds = results.musicians().stream()
                .map(MusicianCandidate::id)
                .collect(Collectors.toSet());
        Set<UUID> validOpportunityIds = results.opportunities().stream()
                .map(OpportunityCandidate::id)
                .collect(Collectors.toSet());

        Map<UUID, String> musicianReasons = verifyReasons(
                payload.musicianReasons(), validMusicianIds, "musician", warnings
        );
        Map<UUID, String> opportunityReasons = verifyReasons(
                payload.opportunityReasons(), validOpportunityIds, "opportunity", warnings
        );

        List<MusicianMatch> musicianMatches = results.musicians().stream()
                .map(m -> {
                    String llmReason = musicianReasons.get(m.id());
                    return llmReason != null
                            ? new MusicianMatch(m, llmReason, "LLM")
                            : new MusicianMatch(m, fallbackResponder.buildMusicianReason(m, criteria), "FALLBACK");
                })
                .toList();

        List<OpportunityMatch> opportunityMatches = results.opportunities().stream()
                .map(o -> {
                    String llmReason = opportunityReasons.get(o.id());
                    return llmReason != null
                            ? new OpportunityMatch(o, llmReason, "LLM")
                            : new OpportunityMatch(o, fallbackResponder.buildOpportunityReason(o, criteria), "FALLBACK");
                })
                .toList();

        String summary = (payload.summary() != null && !payload.summary().isBlank())
                ? payload.summary().trim()
                : fallbackResponder.build(criteria, results).summary();

        List<String> refinements = cleanRefinements(payload.refinementSuggestions(), criteria, results);
        return new GroundedNarrative(summary, musicianMatches, opportunityMatches, refinements, List.copyOf(warnings));
    }

    private Map<String, Object> buildGroundingContext(BackendDiscoveryResults results) {
        List<Map<String, Object>> musicians = results.musicians().stream()
                .map(m -> {
                    Map<String, Object> row = new HashMap<>();
                    row.put("id", m.id());
                    row.put("displayName", m.displayName());
                    row.put("roles", m.musicalRoles());
                    row.put("genres", m.genres());
                    row.put("skills", m.skills());
                    row.put("experienceLevel", m.experienceLevel());
                    row.put("collaborationMode", m.collaborationMode());
                    row.put("city", m.city());
                    row.put("country", m.country());
                    return row;
                })
                .toList();

        List<Map<String, Object>> opportunities = results.opportunities().stream()
                .map(o -> {
                    Map<String, Object> row = new HashMap<>();
                    row.put("id", o.id());
                    row.put("title", o.title());
                    row.put("genre", o.genre());
                    row.put("experienceLevel", o.experienceLevel());
                    row.put("collaborationMode", o.collaborationMode());
                    row.put("city", o.city());
                    row.put("country", o.country());
                    row.put("remainingPositions", o.remainingPositions());
                    row.put("roles", o.roleRequirements());
                    return row;
                })
                .toList();

        return Map.of("musicians", musicians, "opportunities", opportunities);
    }

    private Map<UUID, String> verifyReasons(
            List<GroundedExplanationPayload.ItemReason> rawReasons,
            Set<UUID> allowedIds,
            String kind,
            List<String> warnings
    ) {
        Map<UUID, String> verified = new HashMap<>();
        if (rawReasons == null) {
            return verified;
        }
        int dropped = 0;
        for (GroundedExplanationPayload.ItemReason item : rawReasons) {
            if (item == null || item.id() == null || item.reason() == null || item.reason().isBlank()) {
                continue;
            }
            try {
                UUID id = UUID.fromString(item.id().trim());
                if (allowedIds.contains(id)) {
                    verified.putIfAbsent(id, item.reason().trim());
                } else {
                    dropped++;
                }
            } catch (IllegalArgumentException ex) {
                dropped++;
            }
        }
        if (dropped > 0) {
            log.warn("Dropped {} ungrounded {} explanation ID(s) from LLM output", dropped, kind);
            warnings.add("Ignored " + dropped + " ungrounded " + kind + " reference(s) from AI explanation");
        }
        return verified;
    }

    private List<String> cleanRefinements(
            List<String> raw,
            ExtractedSearchCriteria criteria,
            BackendDiscoveryResults results
    ) {
        if (raw == null) {
            return fallbackResponder.buildRefinements(criteria, results);
        }
        List<String> cleaned = raw.stream()
                .filter(s -> s != null && !s.isBlank())
                .map(String::trim)
                .distinct()
                .limit(3)
                .toList();
        return cleaned.isEmpty() ? fallbackResponder.buildRefinements(criteria, results) : cleaned;
    }

    private String invokeModel(String systemPrompt, String userPrompt) {
        try {
            return promptExecutor.complete(systemPrompt, userPrompt);
        } catch (RestClientException ex) {
            throw new AiProviderUnavailableException("AI explanation service is currently unavailable", ex);
        } catch (RuntimeException ex) {
            if (isTransportFailure(ex)) {
                throw new AiProviderUnavailableException("AI explanation service is currently unavailable", ex);
            }
            throw ex;
        }
    }

    private GroundedExplanationPayload parsePayload(String rawOutput) {
        if (rawOutput == null || rawOutput.isBlank()) {
            throw new InvalidExtractionOutputException("LLM returned an empty explanation");
        }
        Matcher matcher = CODE_FENCE_PATTERN.matcher(rawOutput);
        String cleaned = matcher.matches() ? matcher.group(1).trim() : rawOutput.trim();
        try {
            GroundedExplanationPayload payload = outputConverter.convert(cleaned);
            if (payload == null) {
                throw new InvalidExtractionOutputException("LLM explanation parsed to null");
            }
            return payload;
        } catch (RuntimeException ex) {
            throw new InvalidExtractionOutputException(
                    "LLM explanation could not be parsed as expected JSON",
                    ex
            );
        }
    }

    private String toCompactJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize grounding context", ex);
        }
    }

    private boolean isTransportFailure(Throwable ex) {
        Throwable cursor = ex;
        while (cursor != null) {
            if (cursor instanceof RestClientException || cursor instanceof java.net.SocketTimeoutException
                    || cursor instanceof java.net.ConnectException) {
                return true;
            }
            cursor = cursor.getCause();
        }
        return false;
    }

    public record GroundedNarrative(
            String summary,
            List<MusicianMatch> musicianMatches,
            List<OpportunityMatch> opportunityMatches,
            List<String> refinementSuggestions,
            List<String> warnings
    ) {
    }
}
