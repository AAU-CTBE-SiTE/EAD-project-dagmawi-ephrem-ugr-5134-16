package com.jambridge.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jambridge.ai.service.SpringAiPromptExecutor;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.net.SocketTimeoutException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestClient;

/**
 * End-to-end integration tests exercising the real JamBridge AI discovery pipeline:
 * SecurityConfig → AiDiscoveryController → AiDiscoveryAssistantService → CriteriaExtractionService
 * / FallbackCriteriaExtractor → CriteriaNormalizer → BackendDiscoveryService →
 * Identity/CollaborationDiscoveryClient → GroundedExplanationService / GroundedFallbackResponder.
 * <p>
 * Only external boundaries (Ollama LLM call and downstream HTTP servers) are stubbed.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AiDiscoveryEndToEndIntegrationTest {

    private static final String ISSUER = "https://identity.jambridge.local";
    private static final UUID MUSICIAN_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID HIDDEN_MUSICIAN_ID = UUID.fromString("11111111-1111-1111-1111-999999999999");
    private static final UUID OPPORTUNITY_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID DRAFT_OPPORTUNITY_ID = UUID.fromString("22222222-2222-2222-2222-999999999999");
    private static final UUID HALLUCINATED_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder testJwtEncoder;

    @Autowired
    @Qualifier("identityMockServer")
    private MockRestServiceServer identityServer;

    @Autowired
    @Qualifier("collaborationMockServer")
    private MockRestServiceServer collaborationServer;

    @MockitoBean
    private SpringAiPromptExecutor promptExecutor;

    @BeforeEach
    void resetServers() {
        identityServer.reset();
        collaborationServer.reset();
    }

    @Test
    void fullAiFlowGroundsRealRecordsForwardsJwtFiltersPrivateDataAndDropsHallucinatedIds() throws Exception {
        String token = signToken("00000000-0000-0000-0000-000000000042");

        when(promptExecutor.complete(anyString(), anyString()))
                .thenReturn("""
                        {
                          "target": "BOTH",
                          "roles": ["bassist"],
                          "genres": ["Neo-Soul"],
                          "skills": [],
                          "experienceLevel": "advanced",
                          "collaborationMode": "remote",
                          "onlyAvailableRoles": true,
                          "assumptions": []
                        }
                        """)
                .thenReturn("""
                        ```json
                        {
                          "summary": "Found 1 discoverable bassist and 1 open opportunity.",
                          "musicianReasons": [
                            {"id": "%s", "reason": "Remote advanced Neo-Soul bassist."},
                            {"id": "%s", "reason": "Invented musician that must be dropped."}
                          ],
                          "opportunityReasons": [
                            {"id": "%s", "reason": "Open Neo-Soul project seeking a bassist."}
                          ],
                          "refinementSuggestions": ["Filter by skill such as Ableton Live."]
                        }
                        ```
                        """.formatted(MUSICIAN_ID, HALLUCINATED_ID, OPPORTUNITY_ID));

        identityServer.expect(method(HttpMethod.GET))
                .andExpect(requestTo(containsString("/api/v1/musicians?")))
                .andExpect(requestTo(containsString("role=BASSIST")))
                .andExpect(requestTo(containsString("genre=Neo-Soul")))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andRespond(withSuccess(musiciansPayloadWithHiddenRow(), MediaType.APPLICATION_JSON));

        collaborationServer.expect(method(HttpMethod.GET))
                .andExpect(requestTo(containsString("/api/v1/opportunities?")))
                .andExpect(requestTo(containsString("status=OPEN")))
                .andExpect(requestTo(containsString("onlyAvailableRoles=true")))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andRespond(withSuccess(opportunitiesPayloadWithDraftRow(), MediaType.APPLICATION_JSON));

        String body = mockMvc.perform(post("/api/v1/ai/discover")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"advanced remote Neo-Soul bassist or open projects","limit":5}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("AI"))
                .andExpect(jsonPath("$.degraded").value(false))
                .andExpect(jsonPath("$.readOnly").value(true))
                .andExpect(jsonPath("$.extractionSource").value("LLM"))
                .andExpect(jsonPath("$.explanationSource").value("LLM"))
                .andExpect(jsonPath("$.musicianMatches.length()").value(1))
                .andExpect(jsonPath("$.musicianMatches[0].musician.id").value(MUSICIAN_ID.toString()))
                .andExpect(jsonPath("$.musicianMatches[0].reasonSource").value("LLM"))
                .andExpect(jsonPath("$.opportunityMatches.length()").value(1))
                .andExpect(jsonPath("$.opportunityMatches[0].opportunity.id").value(OPPORTUNITY_ID.toString()))
                .andExpect(jsonPath("$.warnings[0]").value(containsString("ungrounded musician")))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(body).doesNotContain("secret@example.com");
        assertThat(body).doesNotContain(HIDDEN_MUSICIAN_ID.toString());
        assertThat(body).doesNotContain(DRAFT_OPPORTUNITY_ID.toString());
        assertThat(body).doesNotContain(HALLUCINATED_ID.toString());

        identityServer.verify();
        collaborationServer.verify();
        verify(promptExecutor, times(2)).complete(anyString(), anyString());
    }

    @Test
    void fallsBackToDeterministicSearchWithoutSecondLlmCallWhenOllamaTimesOut() throws Exception {
        String token = signToken("00000000-0000-0000-0000-000000000077");

        when(promptExecutor.complete(anyString(), anyString()))
                .thenThrow(new RuntimeException("wrapper", new SocketTimeoutException("Read timed out")));

        identityServer.expect(method(HttpMethod.GET))
                .andExpect(requestTo(containsString("/api/v1/musicians?")))
                .andExpect(requestTo(containsString("role=BASSIST")))
                .andExpect(requestTo(containsString("collaborationMode=REMOTE")))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andRespond(withSuccess(musiciansPayloadWithHiddenRow(), MediaType.APPLICATION_JSON));

        mockMvc.perform(post("/api/v1/ai/discover")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"remote bassist"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("FALLBACK"))
                .andExpect(jsonPath("$.degraded").value(true))
                .andExpect(jsonPath("$.readOnly").value(true))
                .andExpect(jsonPath("$.extractionSource").value("FALLBACK"))
                .andExpect(jsonPath("$.explanationSource").value("FALLBACK"))
                .andExpect(jsonPath("$.musicianMatches.length()").value(1))
                .andExpect(jsonPath("$.musicianMatches[0].reasonSource").value("FALLBACK"))
                .andExpect(jsonPath("$.refinementSuggestions").isNotEmpty());

        identityServer.verify();
        collaborationServer.verify();
        verify(promptExecutor, times(1)).complete(anyString(), anyString());
    }

    @Test
    void returnsPartialFallbackWhenExtractionSucceedsButExplanationReturnsInvalidJson() throws Exception {
        String token = signToken("00000000-0000-0000-0000-000000000055");

        when(promptExecutor.complete(anyString(), anyString()))
                .thenReturn("""
                        {"target":"MUSICIANS","roles":["bassist"],"genres":["Neo-Soul"]}
                        """)
                .thenReturn("Here is my unparseable freeform answer!");

        identityServer.expect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andRespond(withSuccess(musiciansPayloadWithHiddenRow(), MediaType.APPLICATION_JSON));

        mockMvc.perform(post("/api/v1/ai/discover")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"Neo-Soul bassist"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("PARTIAL_FALLBACK"))
                .andExpect(jsonPath("$.degraded").value(true))
                .andExpect(jsonPath("$.extractionSource").value("LLM"))
                .andExpect(jsonPath("$.explanationSource").value("FALLBACK"))
                .andExpect(jsonPath("$.musicianMatches.length()").value(1))
                .andExpect(jsonPath("$.musicianMatches[0].reasonSource").value("FALLBACK"));

        identityServer.verify();
    }

    @Test
    void propagatesDownstreamUnauthorizedAs401InsteadOfSwallowingIt() throws Exception {
        String token = signToken("00000000-0000-0000-0000-000000000088");

        when(promptExecutor.complete(anyString(), anyString()))
                .thenReturn("not valid json");

        identityServer.expect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        mockMvc.perform(post("/api/v1/ai/discover")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"find a drummer"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("urn:jambridge:error:unauthorized"));

        identityServer.verify();
    }

    private String musiciansPayloadWithHiddenRow() {
        return """
                {
                  "content": [
                    {
                      "id": "%s",
                      "userId": "33333333-3333-3333-3333-333333333333",
                      "displayName": "Maya Bass",
                      "bio": "Neo-Soul specialist",
                      "experienceLevel": "ADVANCED",
                      "collaborationMode": "REMOTE",
                      "city": "Toronto",
                      "country": "Canada",
                      "discoverable": true,
                      "musicalRoles": ["BASSIST"],
                      "genres": ["Neo-Soul"],
                      "skills": ["Slap Bass"],
                      "email": "secret@example.com"
                    },
                    {
                      "id": "%s",
                      "userId": "44444444-4444-4444-4444-444444444444",
                      "displayName": "Hidden Musician",
                      "bio": "Should never leak",
                      "experienceLevel": "ADVANCED",
                      "collaborationMode": "REMOTE",
                      "discoverable": false,
                      "musicalRoles": ["BASSIST"],
                      "genres": ["Neo-Soul"],
                      "skills": []
                    }
                  ],
                  "page": 0,
                  "size": 10,
                  "totalElements": 1,
                  "totalPages": 1,
                  "hasNext": false,
                  "hasPrevious": false
                }
                """.formatted(MUSICIAN_ID, HIDDEN_MUSICIAN_ID);
    }

    private String opportunitiesPayloadWithDraftRow() {
        return """
                {
                  "content": [
                    {
                      "id": "%s",
                      "creatorId": "55555555-5555-5555-5555-555555555555",
                      "title": "Velvet Groove Sessions",
                      "description": "Neo-Soul EP",
                      "genre": "Neo-Soul",
                      "experienceLevel": "ADVANCED",
                      "collaborationMode": "REMOTE",
                      "status": "OPEN",
                      "expired": false,
                      "totalOpenPositions": 1,
                      "totalFilledPositions": 0,
                      "remainingPositions": 1,
                      "roleRequirements": [
                        {
                          "id": "66666666-6666-6666-6666-666666666666",
                          "musicalRole": "BASSIST",
                          "openPositions": 1,
                          "filledPositions": 0,
                          "remainingPositions": 1
                        }
                      ]
                    },
                    {
                      "id": "%s",
                      "creatorId": "77777777-7777-7777-7777-777777777777",
                      "title": "Secret Draft Opportunity",
                      "description": "Must never leak",
                      "genre": "Neo-Soul",
                      "status": "DRAFT",
                      "expired": false,
                      "totalOpenPositions": 1,
                      "totalFilledPositions": 0,
                      "remainingPositions": 1,
                      "roleRequirements": []
                    }
                  ],
                  "page": 0,
                  "size": 10,
                  "totalElements": 1,
                  "totalPages": 1,
                  "hasNext": false,
                  "hasPrevious": false
                }
                """.formatted(OPPORTUNITY_ID, DRAFT_OPPORTUNITY_ID);
    }

    private String signToken(String subject) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(subject)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("roles", List.of("ROLE_USER"))
                .build();
        return testJwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).keyId("e2e-kid").build(),
                claims
        )).getTokenValue();
    }

    @TestConfiguration
    static class EndToEndTestConfig {

        @Bean
        RSAKey e2eRsaKey() throws Exception {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair keyPair = generator.generateKeyPair();
            return new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
                    .privateKey((RSAPrivateKey) keyPair.getPrivate())
                    .keyID("e2e-kid")
                    .build();
        }

        @Bean
        JwtEncoder e2eJwtEncoder(RSAKey e2eRsaKey) {
            return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(e2eRsaKey)));
        }

        @Bean
        @Primary
        JwtDecoder e2eJwtDecoder(RSAKey e2eRsaKey) throws Exception {
            NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(e2eRsaKey.toRSAPublicKey()).build();
            decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
            return decoder;
        }

        @Bean
        RestClient.Builder identityTestRestClientBuilder() {
            return RestClient.builder().baseUrl("http://127.0.0.1:8081");
        }

        @Bean
        @Qualifier("identityMockServer")
        MockRestServiceServer identityMockServer(
                @Qualifier("identityTestRestClientBuilder") RestClient.Builder builder
        ) {
            return MockRestServiceServer.bindTo(builder).build();
        }

        @Bean
        @Primary
        @Qualifier("identityRestClient")
        RestClient mockIdentityRestClient(
                @Qualifier("identityTestRestClientBuilder") RestClient.Builder builder,
                @Qualifier("identityMockServer") MockRestServiceServer ignored
        ) {
            return builder.build();
        }

        @Bean
        RestClient.Builder collaborationTestRestClientBuilder() {
            return RestClient.builder().baseUrl("http://127.0.0.1:8082");
        }

        @Bean
        @Qualifier("collaborationMockServer")
        MockRestServiceServer collaborationMockServer(
                @Qualifier("collaborationTestRestClientBuilder") RestClient.Builder builder
        ) {
            return MockRestServiceServer.bindTo(builder).build();
        }

        @Bean
        @Primary
        @Qualifier("collaborationRestClient")
        RestClient mockCollaborationRestClient(
                @Qualifier("collaborationTestRestClientBuilder") RestClient.Builder builder,
                @Qualifier("collaborationMockServer") MockRestServiceServer ignored
        ) {
            return builder.build();
        }
    }
}
