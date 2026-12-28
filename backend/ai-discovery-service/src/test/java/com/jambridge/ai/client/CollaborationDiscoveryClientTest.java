package com.jambridge.ai.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.jambridge.ai.dto.CollaborationMode;
import com.jambridge.ai.dto.DiscoveryTarget;
import com.jambridge.ai.dto.ExperienceLevel;
import com.jambridge.ai.dto.ExtractedSearchCriteria;
import com.jambridge.ai.dto.OpportunityCandidate;
import com.jambridge.ai.dto.PagedResult;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class CollaborationDiscoveryClientTest {

    private static final String BASE_URL = "http://collaboration-service";

    @Test
    void alwaysPinsStatusOpenMapsPrimaryGenreAndForwardsJwt() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        CollaborationDiscoveryClient client = new CollaborationDiscoveryClient(builder.build());

        server.expect(method(HttpMethod.GET))
                .andExpect(requestTo(containsString("/api/v1/opportunities?")))
                .andExpect(requestTo(containsString("status=OPEN")))
                .andExpect(requestTo(containsString("genre=Jazz")))
                .andExpect(requestTo(containsString("role=DRUMMER")))
                .andExpect(requestTo(containsString("onlyAvailableRoles=true")))
                .andExpect(requestTo(containsString("experienceLevel=INTERMEDIATE")))
                .andExpect(requestTo(containsString("collaborationMode=HYBRID")))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer caller-jwt-xyz"))
                .andRespond(withSuccess(
                        """
                        {
                          "content": [{
                            "id": "33333333-3333-3333-3333-333333333333",
                            "creatorId": "44444444-4444-4444-4444-444444444444",
                            "title": "Late Night Quartet",
                            "description": "Seeking groove drummer",
                            "genre": "Jazz",
                            "experienceLevel": "INTERMEDIATE",
                            "collaborationMode": "HYBRID",
                            "city": "Chicago",
                            "country": "USA",
                            "status": "OPEN",
                            "expired": false,
                            "totalOpenPositions": 1,
                            "totalFilledPositions": 0,
                            "remainingPositions": 1,
                            "roleRequirements": [{
                              "id": "55555555-5555-5555-5555-555555555555",
                              "musicalRole": "DRUMMER",
                              "openPositions": 1,
                              "filledPositions": 0,
                              "remainingPositions": 1
                            }]
                          }],
                          "page": 0,
                          "size": 8,
                          "totalElements": 1,
                          "totalPages": 1,
                          "hasNext": false,
                          "hasPrevious": false
                        }
                        """,
                        MediaType.APPLICATION_JSON
                ));

        ExtractedSearchCriteria criteria = new ExtractedSearchCriteria(
                DiscoveryTarget.OPPORTUNITIES,
                null,
                List.of("DRUMMER"),
                List.of("Jazz", "Funk"),
                List.of(),
                ExperienceLevel.INTERMEDIATE,
                CollaborationMode.HYBRID,
                "Chicago",
                "USA",
                true,
                List.of()
        );

        PagedResult<OpportunityCandidate> result = client.searchOpportunities(criteria, "caller-jwt-xyz", 8);

        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.safeContent().getFirst().title()).isEqualTo("Late Night Quartet");
        assertThat(result.safeContent().getFirst().roleRequirements()).hasSize(1);
        server.verify();
    }
}
