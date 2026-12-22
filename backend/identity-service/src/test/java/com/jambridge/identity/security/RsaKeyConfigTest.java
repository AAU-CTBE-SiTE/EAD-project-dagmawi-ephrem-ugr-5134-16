package com.jambridge.identity.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.jwk.RSAKey;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

class RsaKeyConfigTest {

    @TempDir
    Path tempDir;

    @Test
    void loadsRsaPemKeypairAndRoundTripsSignedJwt() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keyPair = generator.generateKeyPair();

        Path privatePem = tempDir.resolve("jwt-private.pem");
        Path publicPem = tempDir.resolve("jwt-public.pem");
        Files.writeString(privatePem, toPem("PRIVATE KEY", keyPair.getPrivate().getEncoded()), StandardCharsets.UTF_8);
        Files.writeString(publicPem, toPem("PUBLIC KEY", keyPair.getPublic().getEncoded()), StandardCharsets.UTF_8);

        JwtProperties props = new JwtProperties(
                "https://identity.jambridge.local",
                3600,
                "pem-test-kid",
                privatePem.toUri().toString(),
                publicPem.toUri().toString(),
                false
        );

        RsaKeyConfig config = new RsaKeyConfig();
        RSAKey rsaKey = config.rsaKey(props, new DefaultResourceLoader());
        JwtEncoder encoder = config.jwtEncoder(rsaKey);
        JwtDecoder decoder = config.jwtDecoder(rsaKey, props);

        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("https://identity.jambridge.local")
                .subject("user-123")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .build();
        String token = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(SignatureAlgorithm.RS256).keyId("pem-test-kid").build(),
                claims
        )).getTokenValue();

        Jwt decoded = decoder.decode(token);
        assertThat(decoded.getSubject()).isEqualTo("user-123");
        assertThat(decoded.getIssuer().toString()).isEqualTo("https://identity.jambridge.local");
        assertThat(config.publicJwkSet(rsaKey).toJSONObject().toString()).doesNotContain("\"d\"");
    }

    @Test
    void failsWhenKeysMissingAndEphemeralDisabled() {
        JwtProperties props = new JwtProperties("jambridge-identity", 3600, "kid", "", "", false);
        RsaKeyConfig config = new RsaKeyConfig();

        assertThatThrownBy(() -> config.rsaKey(props, new DefaultResourceLoader()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ephemeral key generation is disabled");
    }

    private static String toPem(String type, byte[] der) {
        String encoded = Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(der);
        return "-----BEGIN " + type + "-----\n" + encoded + "\n-----END " + type + "-----\n";
    }
}
