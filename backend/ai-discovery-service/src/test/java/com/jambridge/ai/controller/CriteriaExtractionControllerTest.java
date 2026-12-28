package com.jambridge.ai.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jambridge.ai.dto.CollaborationMode;
import com.jambridge.ai.dto.CriteriaExtractionResponse;
import com.jambridge.ai.dto.DiscoveryTarget;
import com.jambridge.ai.dto.ExperienceLevel;
import com.jambridge.ai.dto.ExtractedSearchCriteria;
import com.jambridge.ai.exception.AiProviderUnavailableException;
import com.jambridge.ai.exception.InvalidExtractionOutputException;
import com.jambridge.ai.service.CriteriaExtractionService;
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
class CriteriaExtractionControllerTest {

    private static final String ISSUER = "https://identity.jambridge.local";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder testJwtEncoder;

    @MockitoBean
    private CriteriaExtractionService extractionService;

    @Test
    void rejectsUnauthenticatedRequestWith401() throws Exception {
        mockMvc.perform(post("/api/v1/ai/criteria/extract")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"Find a jazz drummer in Chicago"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.type").value("urn:jambridge:error:unauthorized"));
    }

    @Test
    void validatesBlankAndTooShortQueriesWith400() throws Exception {
        String token = signToken();

        mockMvc.perform(post("/api/v1/ai/criteria/extract")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"   "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:jambridge:error:validation"))
                .andExpect(jsonPath("$.errors.query").exists());

        mockMvc.perform(post("/api/v1/ai/criteria/extract")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {invalid-json
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:jambridge:error:bad-request"));
    }

    @Test
    void returnsStructuredCriteriaForValidRequest() throws Exception {
        String token = signToken();
        ExtractedSearchCriteria criteria = new ExtractedSearchCriteria(
                DiscoveryTarget.MUSICIANS,
                null,
                List.of("DRUMMER"),
                List.of("Jazz"),
                List.of("Brushes"),
                ExperienceLevel.ADVANCED,
                CollaborationMode.ONSITE,
                "Chicago",
                "USA",
                null,
                List.of()
        );
        when(extractionService.extractCriteria("Find an advanced jazz drummer in Chicago"))
                .thenReturn(new CriteriaExtractionResponse(
                        "Find an advanced jazz drummer in Chicago",
                        criteria,
                        "qwen2.5:3b",
                        "LLM",
                        List.of()
                ));

        mockMvc.perform(post("/api/v1/ai/criteria/extract")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"  Find an advanced jazz drummer in Chicago  "}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.extractionSource").value("LLM"))
                .andExpect(jsonPath("$.criteria.target").value("MUSICIANS"))
                .andExpect(jsonPath("$.criteria.roles[0]").value("DRUMMER"))
                .andExpect(jsonPath("$.criteria.genres[0]").value("Jazz"))
                .andExpect(jsonPath("$.criteria.experienceLevel").value("ADVANCED"))
                .andExpect(jsonPath("$.criteria.city").value("Chicago"));
    }

    @Test
    void mapsInvalidAiOutputTo502AndProviderUnavailableTo503() throws Exception {
        String token = signToken();

        when(extractionService.extractCriteria("bad json query"))
                .thenThrow(new InvalidExtractionOutputException("LLM returned invalid JSON"));

        mockMvc.perform(post("/api/v1/ai/criteria/extract")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"bad json query"}
                                """))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.type").value("urn:jambridge:error:ai-invalid-output"));

        when(extractionService.extractCriteria("ollama down query"))
                .thenThrow(new AiProviderUnavailableException("AI service unavailable", new RuntimeException("refused")));

        mockMvc.perform(post("/api/v1/ai/criteria/extract")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"query":"ollama down query"}
                                """))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.type").value("urn:jambridge:error:ai-unavailable"));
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
        RSAKey extractTestRsaKey() throws Exception {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair keyPair = generator.generateKeyPair();
            return new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
                    .privateKey((RSAPrivateKey) keyPair.getPrivate())
                    .keyID("test-kid")
                    .build();
        }

        @Bean
        JwtEncoder extractTestJwtEncoder(RSAKey extractTestRsaKey) {
            return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(extractTestRsaKey)));
        }

        @Bean
        @Primary
        JwtDecoder extractTestJwtDecoder(RSAKey extractTestRsaKey) throws Exception {
            NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(extractTestRsaKey.toRSAPublicKey()).build();
            decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
            return decoder;
        }
    }
}
