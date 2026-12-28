package com.jambridge.ai.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jambridge.ai.dto.AiDiscoveryResponse;
import com.jambridge.ai.dto.DiscoveryTarget;
import com.jambridge.ai.dto.ExtractedSearchCriteria;
import com.jambridge.ai.service.AiDiscoveryAssistantService;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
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
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class AiDiscoveryControllerTest {

    private static final String ISSUER = "https://identity.jambridge.local";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder testJwtEncoder;

    @MockitoBean
    private AiDiscoveryAssistantService assistantService;

    @Test
    void rejectsUnauthenticatedRequestWith401() throws Exception {
        mockMvc.perform(post("/api/v1/ai/discover")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"Find a drummer"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validatesQueryAndForwardsJwtToAssistant() throws Exception {
        String token = signToken();

        mockMvc.perform(post("/api/v1/ai/discover")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":" "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:jambridge:error:validation"));

        ExtractedSearchCriteria criteria = new ExtractedSearchCriteria(
                DiscoveryTarget.MUSICIANS, null, List.of("DRUMMER"), List.of("Jazz"), List.of(),
                null, null, null, null, null, List.of()
        );
        when(assistantService.discover("Find a jazz drummer", token, 5))
                .thenReturn(new AiDiscoveryResponse(
                        "Find a jazz drummer", "AI", false, true, criteria,
                        "LLM", "LLM", "qwen2.5:3b", "Found 0 matches.",
                        List.of(), List.of(), 0, 0,
                        List.of("Try removing genre filter."), List.of()
                ));

        mockMvc.perform(post("/api/v1/ai/discover")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"  Find a jazz drummer  ","limit":5}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("AI"))
                .andExpect(jsonPath("$.readOnly").value(true))
                .andExpect(jsonPath("$.refinementSuggestions[0]").value("Try removing genre filter."));

        verify(assistantService).discover("Find a jazz drummer", token, 5);
    }

    private String signToken() {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject("00000000-0000-0000-0000-000000000099")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("roles", List.of("ROLE_USER"))
                .build();
        return testJwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).keyId("test-kid").build(),
                claims
        )).getTokenValue();
    }

    @TestConfiguration
    static class TestJwtBeans {

        @Bean
        RSAKey discoverTestRsaKey() throws Exception {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair keyPair = generator.generateKeyPair();
            return new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
                    .privateKey((RSAPrivateKey) keyPair.getPrivate())
                    .keyID("test-kid")
                    .build();
        }

        @Bean
        JwtEncoder discoverTestJwtEncoder(RSAKey discoverTestRsaKey) {
            return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(discoverTestRsaKey)));
        }

        @Bean
        @Primary
        JwtDecoder discoverTestJwtDecoder(RSAKey discoverTestRsaKey) throws Exception {
            NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(discoverTestRsaKey.toRSAPublicKey()).build();
            decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
            return decoder;
        }
    }
}
