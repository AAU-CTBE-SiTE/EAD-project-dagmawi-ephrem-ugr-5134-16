package com.jambridge.identity.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jambridge.identity.dto.AuthResponse;
import com.jambridge.identity.dto.LoginRequest;
import com.jambridge.identity.dto.RegisterRequest;
import com.jambridge.identity.entity.Role;
import com.jambridge.identity.entity.User;
import com.jambridge.identity.exception.EmailAlreadyExistsException;
import com.jambridge.identity.exception.InvalidCredentialsException;
import com.jambridge.identity.repository.RoleRepository;
import com.jambridge.identity.repository.UserRepository;
import com.jambridge.identity.security.JwtService;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthService authService;

    @Test
    void registerRejectsMultiBytePasswordOver72Utf8Bytes() {
        // 20 4-byte emojis = 20 chars (passes @Size(max=72)) but 80 UTF-8 bytes (exceeds BCrypt limit).
        String twentyEmojis = "🎸".repeat(20);
        RegisterRequest request = new RegisterRequest("emoji@example.com", twentyEmojis);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("72 UTF-8 bytes");

        verify(userRepository, never()).save(any());
    }

    @Test
    void registerRejectsExistingEmailWithoutSaving() {
        when(userRepository.existsByEmail("taken@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest("Taken@Example.com", "strongPass123")))
                .isInstanceOf(EmailAlreadyExistsException.class);

        verify(userRepository, never()).save(any());
    }

    @Test
    void registerThrowsWhenDefaultRoleMissing() {
        when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
        when(roleRepository.findByName("ROLE_USER")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.register(new RegisterRequest("new@example.com", "strongPass123")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ROLE_USER");
    }

    @Test
    void loginRejectsDisabledAccountEvenWithCorrectPassword() {
        User disabledUser = new User("disabled@example.com", "hashed");
        disabledUser.setEnabled(false);
        when(userRepository.findByEmail("disabled@example.com")).thenReturn(Optional.of(disabledUser));

        assertThatThrownBy(() -> authService.login(new LoginRequest("disabled@example.com", "correctPass")))
                .isInstanceOf(InvalidCredentialsException.class);

        verify(passwordEncoder, never()).matches(any(), any());
        verify(jwtService, never()).issueAccessToken(any());
    }

    @Test
    void loginReturnsBearerResponseForEnabledUser() {
        User user = new User("ok@example.com", "hashed");
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        user.addRole(new Role("ROLE_USER"));

        when(userRepository.findByEmail("ok@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("strongPass123", "hashed")).thenReturn(true);
        when(jwtService.issueAccessToken(user)).thenReturn("signed.jwt.value");
        when(jwtService.getAccessTokenTtlSeconds()).thenReturn(3600L);

        AuthResponse response = authService.login(new LoginRequest("  OK@example.com ", "strongPass123"));

        assertThat(response.accessToken()).isEqualTo("signed.jwt.value");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(3600L);
        assertThat(response.user().email()).isEqualTo("ok@example.com");
        assertThat(response.user().roles()).containsExactly("ROLE_USER");
    }

    @Test
    void getCurrentUserThrowsWhenAccountMissing() {
        UUID missingId = UUID.randomUUID();
        when(userRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.getCurrentUser(missingId))
                .isInstanceOf(InvalidCredentialsException.class);
    }
}
