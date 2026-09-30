package com.beautyshelf.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JwtTokenProvider {

    private final String secret;
    private final long expirationMillis;
    private SecretKey secretKey;

    public JwtTokenProvider(
        @Value("${app.jwt.secret}") String secret,
        @Value("${app.jwt.expiration-millis}") long expirationMillis
    ) {
        this.secret = secret;
        this.expirationMillis = expirationMillis;
    }

    @PostConstruct
    void initialize() {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 bytes.");
        }

        secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public String createToken(Long userId, String email, long authVersion) {
        Date now = new Date();
        Date expiresAt = new Date(now.getTime() + expirationMillis);

        return Jwts.builder()
            .subject(email)
            .claim("userId", userId)
            .claim("authVersion", authVersion)
            .issuedAt(now)
            .expiration(expiresAt)
            .signWith(secretKey)
            .compact();
    }

    public TokenIdentity getIdentity(String token) {
        Claims claims = parseClaims(token);
        String email = claims.getSubject();
        Object userId = claims.get("userId");
        Object authVersion = claims.get("authVersion");
        if (email == null || email.isBlank() || !(userId instanceof Number id)
            || !(authVersion instanceof Number version) || id.longValue() <= 0 || version.longValue() < 0) {
            throw new IllegalArgumentException("JWT identity is invalid.");
        }
        return new TokenIdentity(id.longValue(), email, version.longValue());
    }

    public record TokenIdentity(Long userId, String email, long authVersion) {
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
            .verifyWith(secretKey)
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }
}
