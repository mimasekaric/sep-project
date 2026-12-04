package com.sep.userservice.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import javax.crypto.spec.SecretKeySpec;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.sep.userservice.config.JwtProperties;
import com.sep.userservice.user.AppUser;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

class TokenServiceTest {

    private static final String SECRET = "test-secret-test-secret-test-secret-123";
    private final JwtProperties properties = new JwtProperties(SECRET, "parking-system", Duration.ofMinutes(15));

    private static NimbusJwtDecoder decoder(String secret, String issuer) {
        var key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(issuer));
        return decoder;
    }

    private static AppUser user() {
        AppUser user = new AppUser();
        user.setId(7L);
        user.setEmail("marko@example.com");
        user.setFirstName("Marko");
        user.setLastName("Markovic");
        return user;
    }

    private TokenService tokenService(Instant now) {
        var key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        return new TokenService(new NimbusJwtEncoder(new ImmutableSecret<>(key)), properties,
                Clock.fixed(now, ZoneOffset.UTC));
    }

    @Test
    void issuedTokenIsValidAndCarriesTheUserId() {
        TokenResponse response = tokenService(Instant.now()).issue(user());

        Jwt jwt = decoder(SECRET, "parking-system").decode(response.accessToken());
        assertThat(jwt.getSubject()).isEqualTo("7");
        assertThat(jwt.getClaimAsString("email")).isEqualTo("marko@example.com");
        assertThat(response.expiresIn()).isEqualTo(900);
        assertThat(response.toString()).doesNotContain(response.accessToken());
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        String token = tokenService(Instant.now()).issue(user()).accessToken();

        assertThatThrownBy(() -> decoder("another-secret-another-secret-12345", "parking-system").decode(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        String token = tokenService(Instant.now().minus(Duration.ofHours(1))).issue(user()).accessToken();

        assertThatThrownBy(() -> decoder(SECRET, "parking-system").decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void shortSecretIsRefusedAtStartup() {
        assertThatThrownBy(() -> new JwtProperties("too-short", "parking-system", Duration.ofMinutes(15)))
                .isInstanceOf(IllegalStateException.class);
    }
}
