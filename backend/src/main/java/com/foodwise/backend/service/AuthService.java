package com.foodwise.backend.service;

import com.foodwise.backend.dto.request.LoginRequest;
import com.foodwise.backend.dto.request.RegisterRequest;
import com.foodwise.backend.dto.response.AuthResponse;
import com.foodwise.backend.dto.response.RegisterResponse;
import com.foodwise.backend.entity.Organization;
import com.foodwise.backend.entity.User;
import com.foodwise.backend.exception.DuplicateEmailException;
import com.foodwise.backend.exception.InvalidCredentialsException;
import com.foodwise.backend.repository.OrganizationRepository;
import com.foodwise.backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Service handling user registration and login authentication.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String INVALID_CREDENTIALS_MESSAGE = "Invalid email or password";

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    /**
     * Atomically registers a new Organization and its initial User.
     */
    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateEmailException("Email is already registered");
        }

        RegisterRequest.OrganizationRequest orgRequest = request.getOrganization();
        Organization organization = Organization.builder()
                .organizationName(orgRequest.getOrganizationName().trim())
                .organizationType(orgRequest.getOrganizationType())
                .addressLine(orgRequest.getAddressLine().trim())
                .city(orgRequest.getCity().trim())
                .state(normalizeOptional(orgRequest.getState()))
                .postalCode(normalizeOptional(orgRequest.getPostalCode()))
                .country(orgRequest.getCountry().trim().toUpperCase(Locale.ROOT))
                .build();

        Organization savedOrganization = organizationRepository.save(organization);

        User user = User.builder()
                .organization(savedOrganization)
                .fullName(request.getFullName().trim())
                .email(normalizedEmail)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .build();

        User savedUser = userRepository.save(user);

        return RegisterResponse.builder()
                .id(savedUser.getId())
                .fullName(savedUser.getFullName())
                .email(savedUser.getEmail())
                .organization(RegisterResponse.OrganizationSummary.builder()
                        .id(savedOrganization.getId())
                        .organizationName(savedOrganization.getOrganizationName())
                        .organizationType(savedOrganization.getOrganizationType())
                        .addressLine(savedOrganization.getAddressLine())
                        .city(savedOrganization.getCity())
                        .state(savedOrganization.getState())
                        .postalCode(savedOrganization.getPostalCode())
                        .country(savedOrganization.getCountry())
                        .build())
                .createdAt(savedUser.getCreatedAt())
                .build();
    }

    /**
     * Authenticates a user by email and password and issues a signed HS256 JWT.
     */
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase(Locale.ROOT);

        User user = userRepository.findWithOrganizationByEmail(normalizedEmail)
                .orElseThrow(() -> new InvalidCredentialsException(INVALID_CREDENTIALS_MESSAGE));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new InvalidCredentialsException(INVALID_CREDENTIALS_MESSAGE);
        }

        String accessToken = jwtService.generateToken(user.getId());

        return AuthResponse.builder()
                .accessToken(accessToken)
                .tokenType("Bearer")
                .expiresIn(jwtService.getExpirationSeconds())
                .user(AuthResponse.UserSummary.builder()
                        .id(user.getId())
                        .fullName(user.getFullName())
                        .email(user.getEmail())
                        .organizationId(user.getOrganization().getId())
                        .organizationName(user.getOrganization().getOrganizationName())
                        .build())
                .build();
    }

    private static String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
