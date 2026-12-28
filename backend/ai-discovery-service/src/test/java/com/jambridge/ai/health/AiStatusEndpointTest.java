package com.jambridge.ai.health;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
class AiStatusEndpointTest {

    private static final String ISSUER = "https://identity.jambridge.local";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder testJwtEncoder;

    @MockitoBean
    private OllamaStatusService ollamaStatusService;

    @Test
    void overallHealthStaysUpWhileOllamaGroupReportsDegraded() throws Exception {
        when(ollamaStatusService.checkStatus()).thenReturn(new OllamaStatus(
                true, false, "http://127.0.0.1:11434", "qwen2.5:3b",
                false, List.of(), "FALLBACK", Instant.now(), "Ollama offline"
        ));

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/actuator/health/ai"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DEGRADED"))
                .andExpect(jsonPath("$.components.ollama.details.mode").value("FALLBACK"));
    }

    @Test
    void ollamaGroupReportsUpWhenModelIsAvailable() throws Exception {
        when(ollamaStatusService.checkStatus()).thenReturn(new OllamaStatus(
                true, true, "http://127.0.0.1:11434", "qwen2.5:3b",
                true, List.of("qwen2.5:3b"), "AI", Instant.now(), "Ready"
        ));

        mockMvc.perform(get("/actuator/health/ai"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.ollama.details.modelAvailable").value(true));
    }

    @Test
    void aiStatusEndpointRequiresJwtAndReturnsSnapshotWhenAuthenticated() throws Exception {
        when(ollamaStatusService.checkStatus()).thenReturn(new OllamaStatus(
                true, true, "http://127.0.0.1:11434", "qwen2.5:3b",
                true, List.of("qwen2.5:3b"), "AI", Instant.now(), "Ready"
        ));

        mockMvc.perform(get("/api/v1/ai/status"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("urn:jambridge:error:unauthorized"));

        String token = signToken();
        mockMvc.perform(get("/api/v1/ai/status")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reachable").value(true))
                .andExpect(jsonPath("$.model").value("qwen2.5:3b"))
                .andExpect(jsonPath("$.mode").value("AI"));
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
        RSAKey statusTestRsaKey() throws Exception {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair keyPair = generator.generateKeyPair();
            return new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
                    .privateKey((RSAPrivateKey) keyPair.getPrivate())
                    .keyID("test-kid")
                    .build();
        }

        @Bean
        JwtEncoder statusTestJwtEncoder(RSAKey statusTestRsaKey) {
            return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(statusTestRsaKey)));
        }

        @Bean
        @Primary
        JwtDecoder statusTestJwtDecoder(RSAKey statusTestRsaKey) throws Exception {
            NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(statusTestRsaKey.toRSAPublicKey()).build();
            decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
            return decoder;
        }
    }
}
