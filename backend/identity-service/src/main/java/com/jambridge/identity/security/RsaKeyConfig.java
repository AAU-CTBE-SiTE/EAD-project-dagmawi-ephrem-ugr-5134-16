package com.jambridge.identity.security;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.util.StringUtils;

@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class RsaKeyConfig {

    private static final Logger log = LoggerFactory.getLogger(RsaKeyConfig.class);

    @Bean
    public RSAKey rsaKey(JwtProperties properties, ResourceLoader resourceLoader) {
        boolean hasPrivate = StringUtils.hasText(properties.privateKeyPath());
        boolean hasPublic = StringUtils.hasText(properties.publicKeyPath());

        if (hasPrivate != hasPublic) {
            throw new IllegalStateException(
                    "Both jambridge.jwt.private-key-path and jambridge.jwt.public-key-path must be set together"
            );
        }

        if (hasPrivate) {
            RSAPrivateKey privateKey = loadPrivateKey(resourceLoader.getResource(properties.privateKeyPath()));
            RSAPublicKey publicKey = loadPublicKey(resourceLoader.getResource(properties.publicKeyPath()));
            log.info("Loaded RSA JWT keypair (kid={}) from configured paths", properties.keyId());
            return new RSAKey.Builder(publicKey)
                    .privateKey(privateKey)
                    .keyID(properties.keyId())
                    .build();
        }

        if (!properties.generateEphemeralKeyIfMissing()) {
            throw new IllegalStateException(
                    "RSA JWT keys are not configured and ephemeral key generation is disabled"
            );
        }

        log.warn(
                "No RSA JWT keypair configured — generating an ephemeral 2048-bit keypair (kid={}). "
                        + "Tokens will become invalid on restart. Configure JWT_PRIVATE_KEY_PATH and "
                        + "JWT_PUBLIC_KEY_PATH for persistent environments.",
                properties.keyId()
        );
        KeyPair keyPair = generateRsaKeyPair();
        return new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
                .privateKey((RSAPrivateKey) keyPair.getPrivate())
                .keyID(properties.keyId())
                .build();
    }

    @Bean
    public JWKSet publicJwkSet(RSAKey rsaKey) {
        // Expose public key parameters only — never include the private exponent.
        return new JWKSet(rsaKey.toPublicJWK());
    }

    @Bean
    public JwtEncoder jwtEncoder(RSAKey rsaKey) {
        JWKSource<SecurityContext> jwkSource = new ImmutableJWKSet<>(new JWKSet(rsaKey));
        return new NimbusJwtEncoder(jwkSource);
    }

    @Bean
    public JwtDecoder jwtDecoder(RSAKey rsaKey, JwtProperties properties) {
        try {
            NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(rsaKey.toRSAPublicKey()).build();
            decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(properties.issuer()));
            return decoder;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize RS256 JwtDecoder", ex);
        }
    }

    private static KeyPair generateRsaKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("RSA algorithm unavailable", ex);
        }
    }

    private static RSAPrivateKey loadPrivateKey(Resource resource) {
        try {
            byte[] der = decodePem(resource, "PRIVATE KEY");
            return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (IOException | NoSuchAlgorithmException | InvalidKeySpecException ex) {
            throw new IllegalStateException("Failed to load RSA private key (expected PKCS#8 PEM)", ex);
        }
    }

    private static RSAPublicKey loadPublicKey(Resource resource) {
        try {
            byte[] der = decodePem(resource, "PUBLIC KEY");
            return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        } catch (IOException | NoSuchAlgorithmException | InvalidKeySpecException ex) {
            throw new IllegalStateException("Failed to load RSA public key (expected X.509 PEM)", ex);
        }
    }

    private static byte[] decodePem(Resource resource, String type) throws IOException {
        String pem = resource.getContentAsString(StandardCharsets.UTF_8);
        String sanitized = pem
                .replace("-----BEGIN " + type + "-----", "")
                .replace("-----END " + type + "-----", "")
                .replaceAll("\\s+", "");
        return Base64.getMimeDecoder().decode(sanitized);
    }
}
