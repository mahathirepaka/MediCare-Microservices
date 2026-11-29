package com.medicare.auth.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * UNIT TESTS for token creation and verification.
 * No database and no Spring context - just the class under test.
 */
class JwtServiceTest {

    private static final String SECRET =
            "MediCareHealthAllianceSuperSecretSigningKeyMustBeAtLeast256BitsLong2026";

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        // 15 minutes access, 7 days refresh
        jwtService = new JwtService(SECRET, 900000L, 604800000L);
    }

    @Test
    @DisplayName("An access token carries the email, role and userId")
    void accessTokenCarriesClaims() {
        String token = jwtService.generateAccessToken("patient@medicare.com", "PATIENT", 42L);

        Claims claims = jwtService.parse(token);

        assertThat(claims.getSubject()).isEqualTo("patient@medicare.com");
        assertThat(claims.get("role", String.class)).isEqualTo("PATIENT");
        assertThat(claims.get("type", String.class)).isEqualTo("access");
        assertThat(((Number) claims.get("userId")).longValue()).isEqualTo(42L);
    }

    @Test
    @DisplayName("A refresh token is marked as type=refresh so it cannot call APIs")
    void refreshTokenIsMarkedDifferently() {
        Claims claims = jwtService.parse(jwtService.generateRefreshToken("patient@medicare.com"));

        assertThat(claims.get("type", String.class)).isEqualTo("refresh");
        assertThat(claims.get("role")).isNull();
    }

    @Test
    @DisplayName("A token signed with a different secret is rejected")
    void tokenFromAnotherSecretIsRejected() {
        JwtService attacker = new JwtService(
                "AnCompletelyDifferentSecretKeyThatIsAlsoLongEnough123456", 900000L, 604800000L);
        String forged = attacker.generateAccessToken("hacker@evil.com", "ADMIN", 1L);

        assertThatThrownBy(() -> jwtService.parse(forged))
                .isInstanceOf(Exception.class);
    }

    @Test
    @DisplayName("An expired token is rejected")
    void expiredTokenIsRejected() throws InterruptedException {
        JwtService shortLived = new JwtService(SECRET, 1L, 1L);
        String token = shortLived.generateAccessToken("a@b.com", "PATIENT", 1L);

        Thread.sleep(50);

        assertThatThrownBy(() -> shortLived.parse(token))
                .isInstanceOf(Exception.class);
    }
}
