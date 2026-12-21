package com.kbank.security;

import com.kbank.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Date;

@Component
public class JwtService {

    private static final int MIN_SECRET_BYTES = 32;
    private static final String DEFAULT_SECRET = "change_me_to_a_long_random_secret";

    private final SecretKey signingKey;
    private final long expirationMs;
    private final String issuer;
    private final String audience;

    public JwtService(@Value("${security.jwt.secret}") String secret,
                      @Value("${security.jwt.expiration-ms}") long expirationMs,
                      @Value("${security.jwt.issuer:kbank}") String issuer,
                      @Value("${security.jwt.audience:kbank-api}") String audience,
                      Environment environment) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT secret must be configured and at least 32 bytes");
        }
        boolean prod = Arrays.asList(environment.getActiveProfiles()).contains("prod");
        if (DEFAULT_SECRET.equals(secret)) {
            if (prod) {
                throw new IllegalStateException("A strong JWT_SECRET must be configured in production (default secret is not allowed)");
            }
            org.slf4j.LoggerFactory.getLogger(JwtService.class)
                    .warn("Default JWT secret is in use; configure a strong JWT_SECRET for non-local environments");
        }
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
        this.issuer = issuer;
        this.audience = audience;
    }

    public String generateToken(User user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(user.getId().toString())
                .issuer(issuer)
                .audience().add(audience).and()
                .claim("role", user.getRole().name())
                .claim("status", user.getStatus().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(expirationMs)))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public long getExpirationMs() {
        return expirationMs;
    }

    public long extractUserId(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(signingKey)
                .requireIssuer(issuer)
                .requireAudience(audience)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        return Long.parseLong(claims.getSubject());
    }
}
