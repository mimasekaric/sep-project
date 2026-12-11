package com.sep.parkingservice.config;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Every endpoint needs a valid login token (JWT from user-service), except the PSP webhook.
 * Controllers get the logged-in user's id with {@code @AuthenticationPrincipal Jwt jwt} → {@code jwt.getSubject()}.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                // REST API with tokens, no cookies - CSRF protection is not needed
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // called by the PSP, not by a user - its HMAC signature is checked in the controller
                        .requestMatchers("/api/psp-webhook/**").permitAll()
                        // fake PSP, exists only with the "mock-psp" profile (MockPspController)
                        .requestMatchers("/mock-psp/**").permitAll()
                        // TODO remove /api/parking/ping together with PingController (smoke test still uses it)
                        .requestMatchers("/actuator/health/**", "/api/parking/ping", "/error").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(jwt -> { }))
                .build();
    }

    /** Checks the token signature with the same JWT_SECRET that user-service signs with. */
    @Bean
    JwtDecoder jwtDecoder(@Value("${jwt.secret}") String secret) {
        SecretKey key = new SecretKeySpec(secret.getBytes(), "HmacSHA256");
        return NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
    }
}
