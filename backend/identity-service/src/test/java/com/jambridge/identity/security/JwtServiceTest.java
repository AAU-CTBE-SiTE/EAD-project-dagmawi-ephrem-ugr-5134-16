package com.jambridge.identity.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jambridge.identity.entity.Role;
import com.jambridge.identity.entity.User;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.util.ReflectionTestUtils;

class JwtServiceTest {

    @Test
    void issuesRs256TokenWithSortedRolesExpectedTtlAndUniqueJti() {
        JwtEncoder encoder = mock(JwtEncoder.class);
        Jwt stubJwt = mock(Jwt.class);
        when(stubJwt.getTokenValue()).thenReturn("token-value");
        when(encoder.encode(any(JwtEncoderParameters.class))).thenReturn(stubJwt);

        JwtProperties props = new JwtProperties(
                "https://identity.jambridge.local",
                1800,
                "kid-abc",
                "",
                "",
                true
        );
        JwtService service = new JwtService(encoder, props);

        User user = new User("multi@example.com", "hashed");
        UUID userId = UUID.randomUUID();
        ReflectionTestUtils.setField(user, "id", userId);
        user.addRole(new Role("ROLE_USER"));
        user.addRole(new Role("ROLE_ADMIN"));

        String token1 = service.issueAccessToken(user);
        String token2 = service.issueAccessToken(user);
        assertThat(token1).isEqualTo("token-value");
        assertThat(token2).isEqualTo("token-value");

        ArgumentCaptor<JwtEncoderParameters> captor = ArgumentCaptor.forClass(JwtEncoderParameters.class);
        verify(encoder, org.mockito.Mockito.times(2)).encode(captor.capture());

        JwtEncoderParameters first = captor.getAllValues().get(0);
        JwtEncoderParameters second = captor.getAllValues().get(1);

        assertThat(first.getJwsHeader().getAlgorithm()).isEqualTo(SignatureAlgorithm.RS256);
        assertThat(first.getJwsHeader().getKeyId()).isEqualTo("kid-abc");

        JwtClaimsSet claims = first.getClaims();
        assertThat(claims.getSubject()).isEqualTo(userId.toString());
        assertThat(claims.getClaimAsString("iss")).isEqualTo("https://identity.jambridge.local");
        assertThat(claims.getClaimAsString("email")).isEqualTo("multi@example.com");
        assertThat(claims.getClaimAsStringList("roles")).containsExactly("ROLE_ADMIN", "ROLE_USER");
        assertThat(Duration.between(claims.getIssuedAt(), claims.getExpiresAt())).isEqualTo(Duration.ofSeconds(1800));
        assertThat(claims.getId()).isNotBlank().isNotEqualTo(second.getClaims().getId());
    }
}
