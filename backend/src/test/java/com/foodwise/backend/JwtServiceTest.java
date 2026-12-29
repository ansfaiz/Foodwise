package com.foodwise.backend;

import com.foodwise.backend.service.JwtService;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String TEST_SECRET = "test-only-signing-secret-with-at-least-32-bytes-length";

    @Test
    void generateAndExtractUserId_succeeds() {
        JwtService jwtService = new JwtService(TEST_SECRET, 3600);
        String token = jwtService.generateToken(42L);

        assertThat(jwtService.extractUserId(token)).isEqualTo(42L);
        assertThat(jwtService.getExpirationSeconds()).isEqualTo(3600);
    }

    @Test
    void extractUserId_tamperedToken_throwsJwtException() {
        JwtService jwtService = new JwtService(TEST_SECRET, 3600);
        String token = jwtService.generateToken(42L);
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertThatThrownBy(() -> jwtService.extractUserId(tampered))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void constructor_shortSecret_throwsIllegalStateException() {
        assertThatThrownBy(() -> new JwtService("too-short", 3600))
                .isInstanceOf(IllegalStateException.class);
    }
}
