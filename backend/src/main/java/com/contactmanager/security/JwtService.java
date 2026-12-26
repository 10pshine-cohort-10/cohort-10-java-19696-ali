package com.contactmanager.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Creates and verifies the signed JWTs used to authenticate API calls. The subject is the user id. */
@Service
public class JwtService {

    private static final int MIN_SECRET_BYTES = 32;

    private final SecretKey signingKey;
    private final long expirationMinutes;

    public JwtService(@Value("${app.jwt.secret}") String secret,
                      @Value("${app.jwt.expiration-minutes}") long expirationMinutes) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET must be configured");
        }
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("app.jwt.secret must be at least " + MIN_SECRET_BYTES + " characters long");
        }
        if ("change-this-development-secret-to-a-long-random-value-0123456789".equals(secret)) {
            throw new IllegalStateException("JWT_SECRET must not use the repository development key");
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.expirationMinutes = expirationMinutes;
    }

    public String generateToken(Long userId) {
        return generateToken(userId, null);
    }

    public String generateToken(com.contactmanager.entity.User user) {
        return generateToken(user.getId(), user.getSecurityKey());
    }

    private String generateToken(Long userId, String securityKey) {
        Instant now = Instant.now();
        var builder = Jwts.builder()
                .subject(String.valueOf(userId))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expirationMinutes, ChronoUnit.MINUTES)))
                .signWith(signingKey);
        if (securityKey != null) {
            builder.claim("securityKey", securityKey);
        }
        return builder.compact();
    }

    /**
     * Validates signature and expiry and returns the user id.
     *
     * @throws io.jsonwebtoken.JwtException     if the token is malformed, tampered with or expired
     * @throws IllegalArgumentException         if the token is empty or the subject is not a number
     */
    public Long extractUserId(String token) {
        return Long.valueOf(parseClaims(token).getSubject());
    }

    public String extractSecurityKey(String token) {
        Object value = parseClaims(token).get("securityKey");
        return value == null ? null : value.toString();
    }

    private Claims parseClaims(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        return claims;
    }

    public long getExpirationSeconds() {
        return expirationMinutes * 60;
    }
}
