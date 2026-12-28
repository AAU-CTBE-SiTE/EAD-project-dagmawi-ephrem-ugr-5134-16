package com.jambridge.ai.service;

import com.jambridge.ai.client.BackendDiscoveryException;
import com.jambridge.ai.client.CollaborationDiscoveryClient;
import com.jambridge.ai.client.IdentityDiscoveryClient;
import com.jambridge.ai.config.BackendClientProperties;
import com.jambridge.ai.dto.BackendDiscoveryResults;
import com.jambridge.ai.dto.ExtractedSearchCriteria;
import com.jambridge.ai.dto.MusicianCandidate;
import com.jambridge.ai.dto.OpportunityCandidate;
import com.jambridge.ai.dto.PagedResult;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Coordinates read-only backend discovery calls across {@code identity-service} and
 * {@code collaboration-service} using the caller's forwarded JWT.
 * <p>
 * Auth failures fail fast (never swallow 401/403). Single-service outages degrade partially
 * so results from the healthy peer can still be returned with a clear warning.
 */
@Service
public class BackendDiscoveryService {

    private static final Logger log = LoggerFactory.getLogger(BackendDiscoveryService.class);
    private static final int MAX_ALLOWED_LIMIT = 20;

    private final IdentityDiscoveryClient identityClient;
    private final CollaborationDiscoveryClient collaborationClient;
    private final BackendClientProperties properties;

    public BackendDiscoveryService(
            IdentityDiscoveryClient identityClient,
            CollaborationDiscoveryClient collaborationClient,
            BackendClientProperties properties
    ) {
        this.identityClient = identityClient;
        this.collaborationClient = collaborationClient;
        this.properties = properties;
    }

    public BackendDiscoveryResults search(
            ExtractedSearchCriteria criteria,
            String callerBearerToken,
            Integer requestedLimit
    ) {
        int limit = resolveLimit(requestedLimit);
        List<MusicianCandidate> musicians = List.of();
        long totalMusicians = 0;
        List<OpportunityCandidate> opportunities = List.of();
        long totalOpportunities = 0;
        List<String> warnings = new ArrayList<>();

        if (criteria.searchesMusicians()) {
            try {
                PagedResult<MusicianCandidate> page =
                        identityClient.searchMusicians(criteria, callerBearerToken, limit);
                // Defensive filter in case an upstream contract changes in the future.
                musicians = page.safeContent().stream()
                        .filter(MusicianCandidate::discoverable)
                        .toList();
                totalMusicians = page.totalElements();
            } catch (BackendDiscoveryException ex) {
                if (ex.isUnauthorized()) {
                    throw ex;
                }
                log.warn("Identity discovery unavailable: {}", ex.getMessage());
                warnings.add("Musician search temporarily unavailable (" + ex.getSourceService() + ")");
            }
        }

        if (criteria.searchesOpportunities()) {
            try {
                PagedResult<OpportunityCandidate> page =
                        collaborationClient.searchOpportunities(criteria, callerBearerToken, limit);
                // Defensive filter ensuring drafts never appear in AI discovery results.
                opportunities = page.safeContent().stream()
                        .filter(opp -> !"DRAFT".equalsIgnoreCase(opp.status()))
                        .toList();
                totalOpportunities = page.totalElements();
            } catch (BackendDiscoveryException ex) {
                if (ex.isUnauthorized()) {
                    throw ex;
                }
                log.warn("Collaboration discovery unavailable: {}", ex.getMessage());
                warnings.add("Opportunity search temporarily unavailable (" + ex.getSourceService() + ")");
            }
        }

        return new BackendDiscoveryResults(
                musicians,
                totalMusicians,
                opportunities,
                totalOpportunities,
                List.copyOf(warnings)
        );
    }

    private int resolveLimit(Integer requestedLimit) {
        int base = requestedLimit != null ? requestedLimit : properties.maxResultsPerSource();
        return Math.min(Math.max(base, 1), MAX_ALLOWED_LIMIT);
    }
}
