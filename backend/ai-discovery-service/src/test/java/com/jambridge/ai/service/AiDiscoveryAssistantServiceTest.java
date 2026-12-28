package com.jambridge.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.jambridge.ai.client.BackendDiscoveryException;
import com.jambridge.ai.dto.AiDiscoveryResponse;
import com.jambridge.ai.dto.BackendDiscoveryResults;
import com.jambridge.ai.dto.CollaborationMode;
import com.jambridge.ai.dto.CriteriaExtractionResponse;
import com.jambridge.ai.dto.DiscoveryTarget;
import com.jambridge.ai.dto.ExperienceLevel;
import com.jambridge.ai.dto.ExtractedSearchCriteria;
import com.jambridge.ai.dto.MusicianCandidate;
import com.jambridge.ai.dto.MusicianMatch;
import com.jambridge.ai.exception.AiProviderUnavailableException;
import com.jambridge.ai.exception.InvalidExtractionOutputException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AiDiscoveryAssistantServiceTest {

    private CriteriaExtractionService extractionService;
    private BackendDiscoveryService backendDiscoveryService;
    private GroundedExplanationService explanationService;
    private AiDiscoveryAssistantService assistantService;

    @BeforeEach
    void setUp() {
        extractionService = mock(CriteriaExtractionService.class);
        backendDiscoveryService = mock(BackendDiscoveryService.class);
        explanationService = mock(GroundedExplanationService.class);
        assistantService = new AiDiscoveryAssistantService(
                extractionService,
                new FallbackCriteriaExtractor(),
                backendDiscoveryService,
                explanationService,
                new GroundedFallbackResponder(),
                "qwen2.5:3b"
        );
    }

    @Test
    void returnsFullGroundedAiResponseWhenBothLlmStepsSucceed() {
        ExtractedSearchCriteria criteria = sampleCriteria();
        MusicianCandidate maya = sampleMusician();
        BackendDiscoveryResults backendResults = new BackendDiscoveryResults(List.of(maya), 1, List.of(), 0, List.of());

        when(extractionService.extractCriteria("remote Neo-Soul bassist"))
                .thenReturn(new CriteriaExtractionResponse("remote Neo-Soul bassist", criteria, "qwen2.5:3b", "LLM", List.of()));
        when(backendDiscoveryService.search(criteria, "jwt-abc", 5)).thenReturn(backendResults);
        when(explanationService.generate("remote Neo-Soul bassist", criteria, backendResults))
                .thenReturn(new GroundedExplanationService.GroundedNarrative(
                        "Found 1 strong match.",
                        List.of(new MusicianMatch(maya, "Matches Neo-Soul bassist remotely.", "LLM")),
                        List.of(),
                        List.of("Add a skill filter like Ableton Live."),
                        List.of()
                ));

        AiDiscoveryResponse response = assistantService.discover("remote Neo-Soul bassist", "jwt-abc", 5);

        assertThat(response.mode()).isEqualTo("AI");
        assertThat(response.degraded()).isFalse();
        assertThat(response.readOnly()).isTrue();
        assertThat(response.extractionSource()).isEqualTo("LLM");
        assertThat(response.explanationSource()).isEqualTo("LLM");
        assertThat(response.musicianMatches()).hasSize(1);
    }

    @Test
    void fallsBackGracefullyAndSkipsSecondLlmCallWhenExtractionFails() {
        MusicianCandidate maya = sampleMusician();
        when(extractionService.extractCriteria("remote bassist"))
                .thenThrow(new AiProviderUnavailableException("Ollama down", new RuntimeException()));
        when(backendDiscoveryService.search(any(), eq("jwt-abc"), eq(null)))
                .thenReturn(new BackendDiscoveryResults(List.of(maya), 1, List.of(), 0, List.of()));

        AiDiscoveryResponse response = assistantService.discover("remote bassist", "jwt-abc", null);

        assertThat(response.mode()).isEqualTo("FALLBACK");
        assertThat(response.degraded()).isTrue();
        assertThat(response.readOnly()).isTrue();
        assertThat(response.extractionSource()).isEqualTo("FALLBACK");
        assertThat(response.explanationSource()).isEqualTo("FALLBACK");
        assertThat(response.criteria().roles()).containsExactly("BASSIST");
        assertThat(response.musicianMatches()).hasSize(1);
        assertThat(response.warnings()).anyMatch(w -> w.contains("deterministic"));
        verifyNoInteractions(explanationService);
    }

    @Test
    void usesPartialFallbackWhenExtractionSucceedsButExplanationReturnsInvalidJson() {
        ExtractedSearchCriteria criteria = sampleCriteria();
        MusicianCandidate maya = sampleMusician();
        BackendDiscoveryResults backendResults = new BackendDiscoveryResults(List.of(maya), 1, List.of(), 0, List.of());

        when(extractionService.extractCriteria("remote Neo-Soul bassist"))
                .thenReturn(new CriteriaExtractionResponse("remote Neo-Soul bassist", criteria, "qwen2.5:3b", "LLM", List.of()));
        when(backendDiscoveryService.search(criteria, "jwt-abc", null)).thenReturn(backendResults);
        when(explanationService.generate("remote Neo-Soul bassist", criteria, backendResults))
                .thenThrow(new InvalidExtractionOutputException("invalid json"));

        AiDiscoveryResponse response = assistantService.discover("remote Neo-Soul bassist", "jwt-abc", null);

        assertThat(response.mode()).isEqualTo("PARTIAL_FALLBACK");
        assertThat(response.degraded()).isTrue();
        assertThat(response.extractionSource()).isEqualTo("LLM");
        assertThat(response.explanationSource()).isEqualTo("FALLBACK");
        assertThat(response.musicianMatches().getFirst().reasonSource()).isEqualTo("FALLBACK");
    }

    @Test
    void skipsExplanationLlmCallWhenZeroBackendResultsFound() {
        ExtractedSearchCriteria criteria = sampleCriteria();
        when(extractionService.extractCriteria("rare query"))
                .thenReturn(new CriteriaExtractionResponse("rare query", criteria, "qwen2.5:3b", "LLM", List.of()));
        when(backendDiscoveryService.search(criteria, "jwt-abc", null))
                .thenReturn(new BackendDiscoveryResults(List.of(), 0, List.of(), 0, List.of()));

        AiDiscoveryResponse response = assistantService.discover("rare query", "jwt-abc", null);

        assertThat(response.mode()).isEqualTo("AI");
        assertThat(response.summary()).contains("No matching");
        assertThat(response.refinementSuggestions()).isNotEmpty();
        verifyNoInteractions(explanationService);
    }

    @Test
    void propagatesUnauthorizedBackendFailureInsteadOfSwallowingIt() {
        ExtractedSearchCriteria criteria = sampleCriteria();
        when(extractionService.extractCriteria("query"))
                .thenReturn(new CriteriaExtractionResponse("query", criteria, "qwen2.5:3b", "LLM", List.of()));
        when(backendDiscoveryService.search(criteria, "bad-jwt", null))
                .thenThrow(new BackendDiscoveryException("identity-service", "HTTP 401", true, new RuntimeException()));

        assertThatThrownBy(() -> assistantService.discover("query", "bad-jwt", null))
                .isInstanceOf(BackendDiscoveryException.class)
                .satisfies(ex -> assertThat(((BackendDiscoveryException) ex).isUnauthorized()).isTrue());
    }

    private ExtractedSearchCriteria sampleCriteria() {
        return new ExtractedSearchCriteria(
                DiscoveryTarget.MUSICIANS, null, List.of("BASSIST"), List.of("Neo-Soul"), List.of(),
                ExperienceLevel.ADVANCED, CollaborationMode.REMOTE, null, null, null, List.of()
        );
    }

    private MusicianCandidate sampleMusician() {
        return new MusicianCandidate(
                UUID.randomUUID(), UUID.randomUUID(), "Maya Bass", "bio",
                ExperienceLevel.ADVANCED, CollaborationMode.REMOTE,
                "Toronto", "Canada", true, List.of("BASSIST"),
                List.of("Neo-Soul"), List.of("Slap Bass"), Instant.now(), Instant.now()
        );
    }
}
