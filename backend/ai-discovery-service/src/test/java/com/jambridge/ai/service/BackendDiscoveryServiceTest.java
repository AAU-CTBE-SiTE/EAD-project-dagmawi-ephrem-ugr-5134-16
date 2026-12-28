package com.jambridge.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.jambridge.ai.client.BackendDiscoveryException;
import com.jambridge.ai.client.CollaborationDiscoveryClient;
import com.jambridge.ai.client.IdentityDiscoveryClient;
import com.jambridge.ai.config.BackendClientProperties;
import com.jambridge.ai.dto.BackendDiscoveryResults;
import com.jambridge.ai.dto.CollaborationMode;
import com.jambridge.ai.dto.DiscoveryTarget;
import com.jambridge.ai.dto.ExperienceLevel;
import com.jambridge.ai.dto.ExtractedSearchCriteria;
import com.jambridge.ai.dto.MusicianCandidate;
import com.jambridge.ai.dto.OpportunityCandidate;
import com.jambridge.ai.dto.PagedResult;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class BackendDiscoveryServiceTest {

    private IdentityDiscoveryClient identityClient;
    private CollaborationDiscoveryClient collaborationClient;
    private BackendDiscoveryService service;

    @BeforeEach
    void setUp() {
        identityClient = mock(IdentityDiscoveryClient.class);
        collaborationClient = mock(CollaborationDiscoveryClient.class);
        BackendClientProperties props = new BackendClientProperties(
                "http://identity-service",
                "http://collaboration-service",
                false,
                Duration.ofSeconds(3),
                Duration.ofSeconds(5),
                10
        );
        service = new BackendDiscoveryService(identityClient, collaborationClient, props);
    }

    @Test
    void routesMusiciansOnlyTargetAndFiltersNonDiscoverableDefensively() {
        ExtractedSearchCriteria criteria = new ExtractedSearchCriteria(
                DiscoveryTarget.MUSICIANS, null, List.of("BASSIST"), List.of(), List.of(),
                null, null, null, null, null, List.of()
        );
        MusicianCandidate visible = musician("Visible", true);
        MusicianCandidate hidden = musician("Hidden", false);
        when(identityClient.searchMusicians(criteria, "jwt", 10))
                .thenReturn(new PagedResult<>(List.of(visible, hidden), 0, 10, 2, 1, false, false));

        BackendDiscoveryResults results = service.search(criteria, "jwt", null);

        assertThat(results.musicians()).extracting(MusicianCandidate::displayName).containsExactly("Visible");
        assertThat(results.opportunities()).isEmpty();
        verifyNoInteractions(collaborationClient);
    }

    @Test
    void degradesPartiallyWhenOnePeerIsDownAndFiltersDraftsDefensively() {
        ExtractedSearchCriteria criteria = new ExtractedSearchCriteria(
                DiscoveryTarget.BOTH, null, List.of("DRUMMER"), List.of("Rock"), List.of(),
                null, null, null, null, true, List.of()
        );
        OpportunityCandidate open = opportunity("Open Jam", "OPEN");
        OpportunityCandidate draft = opportunity("Secret Draft", "DRAFT");

        when(identityClient.searchMusicians(criteria, "jwt", 20))
                .thenThrow(new BackendDiscoveryException("identity-service", "down", false, new RuntimeException()));
        when(collaborationClient.searchOpportunities(criteria, "jwt", 20))
                .thenReturn(new PagedResult<>(List.of(open, draft), 0, 20, 2, 1, false, false));

        BackendDiscoveryResults results = service.search(criteria, "jwt", 99);

        assertThat(results.musicians()).isEmpty();
        assertThat(results.opportunities()).extracting(OpportunityCandidate::title).containsExactly("Open Jam");
        assertThat(results.sourceWarnings()).hasSize(1);
        assertThat(results.sourceWarnings().getFirst()).contains("identity-service");
        verify(collaborationClient).searchOpportunities(criteria, "jwt", 20);
    }

    @Test
    void failsFastWhenDownstreamRejectsCallerJwt() {
        ExtractedSearchCriteria criteria = new ExtractedSearchCriteria(
                DiscoveryTarget.BOTH, null, List.of(), List.of(), List.of(),
                null, null, null, null, null, List.of()
        );
        when(identityClient.searchMusicians(criteria, "bad-jwt", 10))
                .thenThrow(new BackendDiscoveryException("identity-service", "HTTP 401", true, new RuntimeException()));

        assertThatThrownBy(() -> service.search(criteria, "bad-jwt", null))
                .isInstanceOf(BackendDiscoveryException.class)
                .satisfies(ex -> assertThat(((BackendDiscoveryException) ex).isUnauthorized()).isTrue());
        verifyNoInteractions(collaborationClient);
    }

    private MusicianCandidate musician(String name, boolean discoverable) {
        return new MusicianCandidate(
                UUID.randomUUID(), UUID.randomUUID(), name, "bio",
                ExperienceLevel.INTERMEDIATE, CollaborationMode.REMOTE,
                "Berlin", "Germany", discoverable, List.of("BASSIST"),
                List.of("Funk"), List.of(), Instant.now(), Instant.now()
        );
    }

    private OpportunityCandidate opportunity(String title, String status) {
        return new OpportunityCandidate(
                UUID.randomUUID(), UUID.randomUUID(), title, "desc", "Rock",
                ExperienceLevel.INTERMEDIATE, CollaborationMode.REMOTE,
                "Berlin", "Germany", status, false, null, 1, 0, 1,
                List.of(), Instant.now(), Instant.now()
        );
    }
}
