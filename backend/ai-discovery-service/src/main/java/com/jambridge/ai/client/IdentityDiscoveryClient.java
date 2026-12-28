package com.jambridge.ai.client;

import com.jambridge.ai.dto.ExtractedSearchCriteria;
import com.jambridge.ai.dto.MusicianCandidate;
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
 * Strictly read-only client calling {@code identity-service}'s {@code GET /api/v1/musicians}.
 * Always forwards the caller's Bearer JWT so {@code discoverable=false} profiles remain hidden.
 */
@Component
public class IdentityDiscoveryClient {

    private static final String SOURCE = "identity-service";
    private static final ParameterizedTypeReference<PagedResult<MusicianCandidate>> RESPONSE_TYPE =
            new ParameterizedTypeReference<>() {};

    private final RestClient restClient;

    public IdentityDiscoveryClient(@Qualifier("identityRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public PagedResult<MusicianCandidate> searchMusicians(
            ExtractedSearchCriteria criteria,
            String callerBearerToken,
            int limit
    ) {
        requireToken(callerBearerToken);
        try {
            PagedResult<MusicianCandidate> result = restClient.get()
                    .uri(uriBuilder -> {
                        uriBuilder.path("/api/v1/musicians")
                                .queryParam("page", 0)
                                .queryParam("size", limit)
                                .queryParam("sortBy", "newest");
                        addIfPresent(uriBuilder, "q", criteria.q());
                        addList(uriBuilder, "role", criteria.roles());
                        addList(uriBuilder, "genre", criteria.genres());
                        addList(uriBuilder, "skill", criteria.skills());
                        if (criteria.experienceLevel() != null) {
                            uriBuilder.queryParam("experienceLevel", criteria.experienceLevel().name());
                        }
                        if (criteria.collaborationMode() != null) {
                            uriBuilder.queryParam("collaborationMode", criteria.collaborationMode().name());
                        }
                        addIfPresent(uriBuilder, "city", criteria.city());
                        addIfPresent(uriBuilder, "country", criteria.country());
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
