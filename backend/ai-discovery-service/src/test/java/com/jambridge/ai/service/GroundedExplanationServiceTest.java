package com.jambridge.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jambridge.ai.dto.BackendDiscoveryResults;
import com.jambridge.ai.dto.CollaborationMode;
import com.jambridge.ai.dto.DiscoveryTarget;
import com.jambridge.ai.dto.ExperienceLevel;
import com.jambridge.ai.dto.ExtractedSearchCriteria;
import com.jambridge.ai.dto.MusicianCandidate;
import com.jambridge.ai.dto.OpportunityCandidate;
import com.jambridge.ai.exception.AiProviderUnavailableException;
import com.jambridge.ai.exception.InvalidExtractionOutputException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.client.ResourceAccessException;

class GroundedExplanationServiceTest {

    private SpringAiPromptExecutor promptExecutor;
    private GroundedExplanationService service;

    @BeforeEach
    void setUp() {
        promptExecutor = mock(SpringAiPromptExecutor.class);
        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
        service = new GroundedExplanationService(
                promptExecutor,
                new GroundedFallbackResponder(),
                objectMapper,
                new ClassPathResource("prompts/grounded-explanation-system.st"),
                new ClassPathResource("prompts/grounded-explanation-user.st")
        );
    }

    @Test
    void groundsMatchesStripsHallucinatedIdsAndBackfillsMissingReasons() {
        UUID realMusicianId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID omittedOpportunityId = UUID.fromString("22222222-2222-2222-2222-222222222222");
        UUID hallucinatedId = UUID.fromString("99999999-9999-9999-9999-999999999999");

        when(promptExecutor.complete(anyString(), anyString())).thenReturn("""
                ```json
                {
                  "summary": "Found 1 matching bassist and 1 open rock opportunity.",
                  "musicianReasons": [
                    {"id": "%s", "reason": "Strong remote Neo-Soul bassist."},
                    {"id": "%s", "reason": "Fake musician hallucinated by model."}
                  ],
                  "opportunityReasons": [
                    {"id": "not-a-uuid", "reason": "Invalid reference."}
                  ],
                  "refinementSuggestions": ["Add a city to narrow matches."]
                }
                ```
                """.formatted(realMusicianId, hallucinatedId));

        ExtractedSearchCriteria criteria = new ExtractedSearchCriteria(
                DiscoveryTarget.BOTH, null, List.of("BASSIST"), List.of("Neo-Soul"), List.of(),
                ExperienceLevel.ADVANCED, CollaborationMode.REMOTE, null, null, true, List.of()
        );
        BackendDiscoveryResults results = new BackendDiscoveryResults(
                List.of(musician(realMusicianId, "Maya Bass")),
                1,
                List.of(opportunity(omittedOpportunityId, "Late Night Jam")),
                1,
                List.of()
        );

        GroundedExplanationService.GroundedNarrative narrative =
                service.generate("remote Neo-Soul bassist", criteria, results);

        assertThat(narrative.musicianMatches()).hasSize(1);
        assertThat(narrative.musicianMatches().getFirst().matchReason()).isEqualTo("Strong remote Neo-Soul bassist.");
        assertThat(narrative.musicianMatches().getFirst().reasonSource()).isEqualTo("LLM");

        // Omitted real opportunity receives a deterministic factual fallback reason.
        assertThat(narrative.opportunityMatches()).hasSize(1);
        assertThat(narrative.opportunityMatches().getFirst().reasonSource()).isEqualTo("FALLBACK");
        assertThat(narrative.opportunityMatches().getFirst().matchReason()).contains("Open opportunity");

        assertThat(narrative.warnings()).hasSize(2);
        assertThat(narrative.refinementSuggestions()).containsExactly("Add a city to narrow matches.");
    }

    @Test
    void throwsInvalidOutputOrUnavailableOnBadLlmResponses() {
        ExtractedSearchCriteria criteria = new ExtractedSearchCriteria(
                DiscoveryTarget.MUSICIANS, null, List.of(), List.of(), List.of(),
                null, null, null, null, null, List.of()
        );
        BackendDiscoveryResults results = new BackendDiscoveryResults(
                List.of(musician(UUID.randomUUID(), "Alex")), 1, List.of(), 0, List.of()
        );

        when(promptExecutor.complete(anyString(), anyString())).thenReturn("not json");
        assertThatThrownBy(() -> service.generate("find bassist", criteria, results))
                .isInstanceOf(InvalidExtractionOutputException.class);

        when(promptExecutor.complete(anyString(), anyString()))
                .thenThrow(new ResourceAccessException("timed out"));
        assertThatThrownBy(() -> service.generate("find bassist", criteria, results))
                .isInstanceOf(AiProviderUnavailableException.class);
    }

    private MusicianCandidate musician(UUID id, String name) {
        return new MusicianCandidate(
                id, UUID.randomUUID(), name, "bio",
                ExperienceLevel.ADVANCED, CollaborationMode.REMOTE,
                "Toronto", "Canada", true, List.of("BASSIST"),
                List.of("Neo-Soul"), List.of("Ableton Live"), Instant.now(), Instant.now()
        );
    }

    private OpportunityCandidate opportunity(UUID id, String title) {
        return new OpportunityCandidate(
                id, UUID.randomUUID(), title, "desc", "Rock",
                ExperienceLevel.INTERMEDIATE, CollaborationMode.REMOTE,
                "Berlin", "Germany", "OPEN", false, null, 1, 0, 1,
                List.of(), Instant.now(), Instant.now()
        );
    }
}
