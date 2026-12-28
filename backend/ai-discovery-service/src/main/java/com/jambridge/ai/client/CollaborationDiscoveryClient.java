package com.jambridge.ai.client;

import com.jambridge.ai.dto.ExtractedSearchCriteria;
import com.jambridge.ai.dto.OpportunityCandidate;
import com.jambridge.ai.dto.PagedResult;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Strictly read-only client calling {@code collaboration-service}'s {@code GET /api/v1/opportunities}.
 * <p>
 * Always forwards the caller's Bearer JWT and pins {@code status=OPEN} so draft, closed,
 * and expired opportunities never leak into AI discovery results.
 */
@Component
public class CollaborationDiscoveryClient {

    private static final String SOURCE = "collaboration-service";
    private static final ParameterizedTypeReference<PagedResult<OpportunityCandidate>> RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient restClient;

    public CollaborationDiscoveryClient(@Qualifier("collaborationRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public PagedResult<OpportunityCandidate> searchOpportunities(
            ExtractedSearchCriteria criteria,
            String callerBearerToken,
            int limit
    ) {
        requireToken(callerBearerToken);
        try {
            PagedResult<OpportunityCandidate> result = restClient.get()
                    .uri(uriBuilder -> {
                        uriBuilder.path("/api/v1/opportunities")
                                .queryParam("status", "OPEN")
                                .queryParam("page", 0)
                                .queryParam("size", limit)
                                .queryParam("sortBy", "newest");
                        addIfPresent(uriBuilder, "q", criteria.q());
                        addList(uriBuilder, "role", criteria.roles());
                        // collaboration-service accepts a single genre param, so map the primary genre.
                        addIfPresent(uriBuilder, "genre", criteria.primaryGenre());
                        if (criteria.experienceLevel() != null) {
                            uriBuilder.queryParam("experienceLevel", criteria.experienceLevel().name());
                        }
                        if (criteria.collaborationMode() != null) {
                            uriBuilder.queryParam("collaborationMode", criteria.collaborationMode().name());
                        }
                        addIfPresent(uriBuilder, "city", criteria.city());
                        addIfPresent(uriBuilder, "country", criteria.country());
                        if (Boolean.TRUE.equals(criteria.onlyAvailableRoles())) {
                            uriBuilder.queryParam("onlyAvailableRoles", true);
                        }
                        return uriBuilder.build();
                    })
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + callerBearerToken)
                    .retrieve()
                    .body(RESPONSE_TYPE);

            if (result == null) {
                return new PagedResult<>(List.of(), 0, limit, 0, 0, false, false);
            }
            return result;
        } catch (RestClientResponseException ex) {
            boolean unauthorized = ex.getStatusCode() == HttpStatus.UNAUTHORIZED
                    || ex.getStatusCode() == HttpStatus.FORBIDDEN;
            throw new BackendDiscoveryException(
                    SOURCE,
                    SOURCE + " returned HTTP " + ex.getStatusCode().value(),
                    unauthorized,
                    ex
            );
        } catch (RestClientException ex) {
            throw new BackendDiscoveryException(
                    SOURCE,
                    "Failed to reach " + SOURCE + ": " + ex.getMessage(),
                    false,
                    ex
            );
        }
    }

    private void requireToken(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Caller Bearer JWT is required to query " + SOURCE);
        }
    }

    private void addIfPresent(org.springframework.web.util.UriBuilder builder, String name, String value) {
        if (value != null && !value.isBlank()) {
            builder.queryParam(name, value);
        }
    }

    private void addList(org.springframework.web.util.UriBuilder builder, String name, List<String> values) {
        if (values != null && !values.isEmpty()) {
            builder.queryParam(name, values.toArray());
        }
    }
}
