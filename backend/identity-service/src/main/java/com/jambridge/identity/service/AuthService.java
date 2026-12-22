package com.jambridge.identity.service;

import com.jambridge.identity.dto.AuthResponse;
import com.jambridge.identity.dto.LoginRequest;
import com.jambridge.identity.dto.RegisterRequest;
import com.jambridge.identity.dto.UserSummaryResponse;
import com.jambridge.identity.entity.Role;
import com.jambridge.identity.entity.User;
import com.jambridge.identity.exception.EmailAlreadyExistsException;
import com.jambridge.identity.exception.InvalidCredentialsException;
import com.jambridge.identity.repository.RoleRepository;
import com.jambridge.identity.repository.UserRepository;
import com.jambridge.identity.security.JwtService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final String DEFAULT_ROLE = "ROLE_USER";
    private static final int BCRYPT_MAX_BYTES = 72;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        if (request.password().getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw new IllegalArgumentException("Password exceeds maximum length of 72 UTF-8 bytes");
        }
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new EmailAlreadyExistsException(normalizedEmail);
        }

        Role defaultRole = roleRepository.findByName(DEFAULT_ROLE)
                .orElseThrow(() -> new IllegalStateException("Default role " + DEFAULT_ROLE + " is missing"));

        User user = new User(normalizedEmail, passwordEncoder.encode(request.password()));
        user.addRole(defaultRole);
        User saved = userRepository.save(user);

        String token = jwtService.issueAccessToken(saved);
        return AuthResponse.bearer(token, jwtService.getAccessTokenTtlSeconds(), toSummary(saved));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(InvalidCredentialsException::new);

        if (!user.isEnabled() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        String token = jwtService.issueAccessToken(user);
        return AuthResponse.bearer(token, jwtService.getAccessTokenTtlSeconds(), toSummary(user));
    }

    @Transactional(readOnly = true)
    public UserSummaryResponse getCurrentUser(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(InvalidCredentialsException::new);
        return toSummary(user);
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static UserSummaryResponse toSummary(User user) {
        List<String> roleNames = user.getRoles().stream()
                .map(Role::getName)
                .sorted()
                .toList();
        return new UserSummaryResponse(user.getId(), user.getEmail(), roleNames, user.getCreatedAt());
    }
}
