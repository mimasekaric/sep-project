package com.sep.userservice.config;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the login tokens (JWT, HMAC-SHA256).
 *
 * @param secret shared with parking-gateway and parking-service, which only validate the tokens;
 *               at least 32 characters, comes from {@code JWT_SECRET} in .env
 * @param issuer value of the {@code iss} claim, checked on every request
 * @param ttl    lifetime of a token; 15 min follows the PCI DSS 8.2.8 idle timeout
 */
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(String secret, String issuer, Duration ttl) {

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET must be set and at least 32 characters long");
        }
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalStateException("jwt.issuer must be set");
        }
        if (ttl == null || ttl.isNegative() || ttl.isZero()) {
            throw new IllegalStateException("jwt.ttl must be a positive duration");
        }
    }

    @Override
    public String toString() {
        // never print the secret (PCI DSS 3/8)
        return "JwtProperties[issuer=" + issuer + ", ttl=" + ttl + "]";
    }
}
