package com.jambridge.ai.service;

import com.jambridge.ai.dto.AiDiscoveryResponse;
import com.jambridge.ai.dto.BackendDiscoveryResults;
import com.jambridge.ai.dto.CriteriaExtractionResponse;
import com.jambridge.ai.dto.ExtractedSearchCriteria;
import com.jambridge.ai.exception.AiProviderUnavailableException;
import com.jambridge.ai.exception.InvalidExtractionOutputException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * End-to-end read-only AI discovery assistant orchestrator.
 * <p>
 * Flow:
 * 1) Extract structured criteria via Ollama (or {@link FallbackCriteriaExtractor} on failure).
 * 2) Execute read-only backend searches with the caller's forwarded Bearer JWT.
 * 3) Generate grounded match explanations and refinements (or {@link GroundedFallbackResponder}).
 */
@Service
public class AiDiscoveryAssistantService {

    private static final Logger log = LoggerFactory.getLogger(AiDiscoveryAssistantService.class);

    private final CriteriaExtractionService extractionService;
    private final FallbackCriteriaExtractor fallbackCriteriaExtractor;
    private final BackendDiscoveryService backendDiscoveryService;
    private final GroundedExplanationService explanationService;
    private final GroundedFallbackResponder fallbackResponder;
    private final String configuredModel;

    public AiDiscoveryAssistantService(
            CriteriaExtractionService extractionService,
            FallbackCriteriaExtractor fallbackCriteriaExtractor,
            BackendDiscoveryService backendDiscoveryService,
            GroundedExplanationService explanationService,
            GroundedFallbackResponder fallbackResponder,
            @Value("${spring.ai.ollama.chat.options.model:qwen2.5:3b}") String configuredModel
    ) {
        this.extractionService = extractionService;
        this.fallbackCriteriaExtractor = fallbackCriteriaExtractor;
        this.backendDiscoveryService = backendDiscoveryService;
        this.explanationService = explanationService;
        this.fallbackResponder = fallbackResponder;
        this.configuredModel = configuredModel;
    }

    public AiDiscoveryResponse discover(String rawQuery, String callerBearerToken, Integer limit) {
        String query = rawQuery == null ? "" : rawQuery.trim();
        List<String> warnings = new ArrayList<>();

        // Step 1: Extract criteria (gracefully fall back to deterministic rules if Ollama fails).
        ExtractedSearchCriteria criteria;
        String extractionSource;
        String modelUsed = configuredModel;
        try {
            CriteriaExtractionResponse extraction = extractionService.extractCriteria(query);
            criteria = extraction.criteria();
            extractionSource = extraction.extractionSource();
            modelUsed = extraction.model();
            warnings.addAll(extraction.warnings());
        } catch (AiProviderUnavailableException | InvalidExtractionOutputException ex) {
            log.warn("Falling back to deterministic criteria extraction: {}", ex.getMessage());
            criteria = fallbackCriteriaExtractor.extract(query);
            extractionSource = "FALLBACK";
            warnings.add("AI criteria extraction unavailable; used deterministic keyword filters.");
        }

        // Step 2: Execute strictly read-only backend searches using caller's JWT.
        // 401/403 propagate immediately; single-peer outages populate results.sourceWarnings().
        BackendDiscoveryResults results = backendDiscoveryService.search(criteria, callerBearerToken, limit);
        warnings.addAll(results.sourceWarnings());

        boolean hasAnyResult = !results.musicians().isEmpty() || !results.opportunities().isEmpty();

        // Step 3: Generate grounded explanations without inventing records.
        String explanationSource;
        String mode;
        String summary;
        var musicianMatches = List.<com.jambridge.ai.dto.MusicianMatch>of();
        var opportunityMatches = List.<com.jambridge.ai.dto.OpportunityMatch>of();
        List<String> refinements;

        if ("LLM".equals(extractionSource) && hasAnyResult) {
            try {
                GroundedExplanationService.GroundedNarrative narrative =
                        explanationService.generate(query, criteria, results);
                summary = narrative.summary();
                musicianMatches = narrative.musicianMatches();
                opportunityMatches = narrative.opportunityMatches();
                refinements = narrative.refinementSuggestions();
                warnings.addAll(narrative.warnings());
                explanationSource = "LLM";
                mode = "AI";
            } catch (AiProviderUnavailableException | InvalidExtractionOutputException ex) {
                log.warn("Falling back to deterministic explanations: {}", ex.getMessage());
                GroundedFallbackResponder.FallbackNarrative fb = fallbackResponder.build(criteria, results);
                summary = fb.summary();
                musicianMatches = fb.musicianMatches();
                opportunityMatches = fb.opportunityMatches();
                refinements = fb.refinementSuggestions();
                warnings.add("AI explanation unavailable; returned factual summary from backend results.");
                explanationSource = "FALLBACK";
                mode = "PARTIAL_FALLBACK";
            }
        } else {
            GroundedFallbackResponder.FallbackNarrative fb = fallbackResponder.build(criteria, results);
            summary = fb.summary();
            musicianMatches = fb.musicianMatches();
            opportunityMatches = fb.opportunityMatches();
            refinements = fb.refinementSuggestions();
            explanationSource = "FALLBACK";
            mode = "LLM".equals(extractionSource) ? "AI" : "FALLBACK";
        }

        boolean degraded = !"AI".equals(mode) || !results.sourceWarnings().isEmpty();

        return new AiDiscoveryResponse(
                query,
                mode,
                degraded,
                true,
                criteria,
                extractionSource,
                explanationSource,
                modelUsed,
                summary,
                musicianMatches,
                opportunityMatches,
                results.totalMusicians(),
                results.totalOpportunities(),
                refinements,
                List.copyOf(warnings)
        );
    }
}
