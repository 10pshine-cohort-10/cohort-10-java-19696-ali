package com.contactmanager.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.JwtException;
import com.contactmanager.entity.User;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-unit-test-secret-1234567890";

    private final JwtService service = new JwtService(SECRET, 5);

    @Test
    void generatedTokenCarriesTheUserId() {
        User user = new User("Ali", "Khan", "ali@example.com", null, "hash");
        java.lang.reflect.Field idField;
        try {
            idField = User.class.getDeclaredField("id");
            idField.setAccessible(true);
            idField.set(user, 42L);
        } catch (ReflectiveOperationException ex) {
            throw new AssertionError(ex);
        }
        String token = service.generateToken(user);

        assertThat(service.extractUserId(token)).isEqualTo(42L);
        assertThat(service.extractSecurityKey(token)).isEqualTo(user.getSecurityKey());
    }

    @Test
    void expirationIsReportedInSeconds() {
        assertThat(service.getExpirationSeconds()).isEqualTo(300L);
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        JwtService otherIssuer = new JwtService("a-completely-different-secret-0987654321!!", 5);
        String token = otherIssuer.generateToken(1L);

        assertThatThrownBy(() -> service.extractUserId(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenWithForgedPayloadIsRejected() {
        String[] parts = service.generateToken(1L).split("\\.");
        String forgedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"999\"}".getBytes(StandardCharsets.UTF_8));
        String forged = parts[0] + "." + forgedPayload + "." + parts[2];

        assertThatThrownBy(() -> service.extractUserId(forged)).isInstanceOf(JwtException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService alreadyExpired = new JwtService(SECRET, -1);
        String token = alreadyExpired.generateToken(1L);

        assertThatThrownBy(() -> service.extractUserId(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void garbageIsRejected() {
        assertThatThrownBy(() -> service.extractUserId("not-a-jwt")).isInstanceOf(JwtException.class);
    }

    @Test
    void tooShortSecretIsRefused() {
        assertThatThrownBy(() -> new JwtService("short", 5))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 32");
    }

    @Test
    void repositoryDevelopmentSecretIsRefused() {
        assertThatThrownBy(() -> new JwtService(
                "change-this-development-secret-to-a-long-random-value-0123456789", 5))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("repository development key");
    }
}
