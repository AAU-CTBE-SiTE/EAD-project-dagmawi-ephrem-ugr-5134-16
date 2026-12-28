package com.jambridge.ai.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jambridge.ai.client.BackendDiscoveryException;
import com.jambridge.ai.dto.BackendDiscoveryResults;
import com.jambridge.ai.dto.ExtractedSearchCriteria;
import com.jambridge.ai.service.BackendDiscoveryService;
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
class BackendDiscoveryControllerTest {

    private static final String ISSUER = "https://identity.jambridge.local";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder testJwtEncoder;

    @MockitoBean
    private BackendDiscoveryService discoveryService;

    @Test
    void rejectsUnauthenticatedRequestWith401() throws Exception {
        mockMvc.perform(post("/api/v1/ai/discovery/search")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"criteria":{"target":"BOTH"}}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void forwardsExactCallerJwtToDiscoveryService() throws Exception {
        String token = signToken();
        when(discoveryService.search(any(ExtractedSearchCriteria.class), eq(token), eq(5)))
                .thenReturn(new BackendDiscoveryResults(List.of(), 0, List.of(), 0, List.of()));

        mockMvc.perform(post("/api/v1/ai/discovery/search")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"criteria":{"target":"MUSICIANS","roles":["BASSIST"]},"limit":5}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMusicians").value(0))
                .andExpect(jsonPath("$.sourceWarnings").isArray());

        verify(discoveryService).search(any(ExtractedSearchCriteria.class), eq(token), eq(5));
    }

    @Test
    void validatesRequiredCriteriaAndMapsUnauthorizedDownstreamTo401() throws Exception {
        String token = signToken();

        mockMvc.perform(post("/api/v1/ai/discovery/search")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"limit":5}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:jambridge:error:validation"));

        when(discoveryService.search(any(ExtractedSearchCriteria.class), eq(token), any()))
                .thenThrow(new BackendDiscoveryException("identity-service", "HTTP 401", true, new RuntimeException()));

        mockMvc.perform(post("/api/v1/ai/discovery/search")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"criteria":{"target":"MUSICIANS"}}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("urn:jambridge:error:unauthorized"));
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
        RSAKey discoveryTestRsaKey() throws Exception {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair keyPair = generator.generateKeyPair();
            return new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
                    .privateKey((RSAPrivateKey) keyPair.getPrivate())
                    .keyID("test-kid")
                    .build();
        }

        @Bean
        JwtEncoder discoveryTestJwtEncoder(RSAKey discoveryTestRsaKey) {
            return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(discoveryTestRsaKey)));
        }

        @Bean
        @Primary
        JwtDecoder discoveryTestJwtDecoder(RSAKey discoveryTestRsaKey) throws Exception {
            NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(discoveryTestRsaKey.toRSAPublicKey()).build();
            decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
            return decoder;
        }
    }
}
