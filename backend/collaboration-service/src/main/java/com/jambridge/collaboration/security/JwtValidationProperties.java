package com.jambridge.collaboration.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "jambridge.jwt")
public record JwtValidationProperties(
        String issuer,
        String jwkSetUri
) {
    public JwtValidationProperties {
        if (issuer == null || issuer.isBlank()) {
            issuer = "https://identity.jambridge.local";
        }
        if (jwkSetUri == null || jwkSetUri.isBlank()) {
            jwkSetUri = "http://localhost:8081/oauth2/jwks";
        }
    }
}
