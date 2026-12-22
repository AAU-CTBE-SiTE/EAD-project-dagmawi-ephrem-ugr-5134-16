package com.jambridge.identity.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "jambridge.jwt")
public record JwtProperties(
        String issuer,
        long accessTokenTtlSeconds,
        String keyId,
        String privateKeyPath,
        String publicKeyPath,
        boolean generateEphemeralKeyIfMissing
) {
    public JwtProperties {
        if (issuer == null || issuer.isBlank()) {
            issuer = "https://identity.jambridge.local";
        }
        if (accessTokenTtlSeconds <= 0) {
            accessTokenTtlSeconds = 3600;
        }
        if (keyId == null || keyId.isBlank()) {
            keyId = "jambridge-rsa-1";
        }
    }
}
