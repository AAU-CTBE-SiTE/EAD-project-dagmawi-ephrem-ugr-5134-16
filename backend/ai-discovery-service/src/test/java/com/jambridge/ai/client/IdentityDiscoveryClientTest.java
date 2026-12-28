package com.jambridge.ai.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.jambridge.ai.dto.CollaborationMode;
import com.jambridge.ai.dto.DiscoveryTarget;
import com.jambridge.ai.dto.ExperienceLevel;
import com.jambridge.ai.dto.ExtractedSearchCriteria;
import com.jambridge.ai.dto.MusicianCandidate;
import com.jambridge.ai.dto.PagedResult;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class IdentityDiscoveryClientTest {

    private static final String BASE_URL = "http://identity-service";

    private IdentityDiscoveryClient buildClient(MockRestServiceServer[] serverHolder) {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        serverHolder[0] = MockRestServiceServer.bindTo(builder).build();
        return new IdentityDiscoveryClient(builder.build());
    }

    @Test
    void sendsGetWithEncodedFiltersAndForwardsCallerJwt() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        IdentityDiscoveryClient client = buildClient(holder);

        holder[0].expect(method(HttpMethod.GET))
                .andExpect(requestTo(containsString("/api/v1/musicians?")))
                .andExpect(requestTo(containsString("page=0")))
                .andExpect(requestTo(containsString("size=5")))
                .andExpect(requestTo(containsString("role=BASSIST")))
                .andExpect(requestTo(containsString("role=PRODUCER")))
                .andExpect(requestTo(containsString("genre=Neo-Soul")))
                .andExpect(requestTo(containsString("skill=Ableton")))
                .andExpect(requestTo(containsString("experienceLevel=ADVANCED")))
                .andExpect(requestTo(containsString("collaborationMode=REMOTE")))
                .andExpect(requestTo(containsString("city=Toronto")))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer user-jwt-123"))
                .andRespond(withSuccess(
                        """
                        {
                          "content": [{
                            "id": "11111111-1111-1111-1111-111111111111",
                            "userId": "22222222-2222-2222-2222-222222222222",
                            "displayName": "Maya Bass",
                            "bio": "Neo-Soul session player",
                            "experienceLevel": "ADVANCED",
                            "collaborationMode": "REMOTE",
                            "city": "Toronto",
                            "country": "Canada",
                            "discoverable": true,
                            "musicalRoles": ["BASSIST"],
                            "genres": ["Neo-Soul"],
                            "skills": ["Ableton Live"],
                            "email": "must-be-ignored@example.com"
                          }],
                          "page": 0,
                          "size": 5,
                          "totalElements": 1,
                          "totalPages": 1,
                          "hasNext": false,
                          "hasPrevious": false
                        }
                        """,
                        MediaType.APPLICATION_JSON
                ));

        ExtractedSearchCriteria criteria = new ExtractedSearchCriteria(
                DiscoveryTarget.MUSICIANS,
                null,
                List.of("BASSIST", "PRODUCER"),
                List.of("Neo-Soul"),
                List.of("Ableton Live"),
                ExperienceLevel.ADVANCED,
                CollaborationMode.REMOTE,
                "Toronto",
                "Canada",
                null,
                List.of()
        );

        PagedResult<MusicianCandidate> result = client.searchMusicians(criteria, "user-jwt-123", 5);

        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.safeContent()).hasSize(1);
        assertThat(result.safeContent().getFirst().displayName()).isEqualTo("Maya Bass");
        holder[0].verify();
    }

    @Test
    void rejectsMissingJwtBeforeMakingNetworkCall() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        IdentityDiscoveryClient client = buildClient(holder);

        ExtractedSearchCriteria criteria = new ExtractedSearchCriteria(
                DiscoveryTarget.MUSICIANS, null, List.of("DRUMMER"), List.of(), List.of(),
                null, null, null, null, null, List.of()
        );

        assertThatThrownBy(() -> client.searchMusicians(criteria, "   ", 10))
                .isInstanceOf(IllegalArgumentException.class);
        holder[0].verify();
    }

    @Test
    void marks401ResponsesAsUnauthorizedException() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        IdentityDiscoveryClient client = buildClient(holder);

        holder[0].expect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        ExtractedSearchCriteria criteria = new ExtractedSearchCriteria(
                DiscoveryTarget.MUSICIANS, null, List.of(), List.of(), List.of(),
                null, null, null, null, null, List.of()
        );

        assertThatThrownBy(() -> client.searchMusicians(criteria, "expired-jwt", 5))
                .isInstanceOf(BackendDiscoveryException.class)
                .satisfies(ex -> assertThat(((BackendDiscoveryException) ex).isUnauthorized()).isTrue());
    }
}
