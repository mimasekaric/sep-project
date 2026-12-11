package com.sep.clientservice.config;

import java.nio.charset.StandardCharsets;
import java.util.Set;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.preauth.x509.SubjectX500PrincipalExtractor;

import com.sep.clientservice.auth.AuthStep;
import com.sep.clientservice.auth.TokenService;

/**
 * Security of client-service. Two separate APIs:
 * <ul>
 *   <li>{@code /internal/**} - called only by other PSP services (transaction-service, plug-ins, ...), never routed
 *       by psp-gateway. Callers authenticate with their TLS client certificate (mTLS); the CN must be one of
 *       {@link #INTERNAL_CLIENTS} (PCI DSS 7: least privilege).</li>
 *   <li>{@code /api/**} - PSP Dashboard, reached through psp-gateway. Users log in with username + password and get
 *       a short-lived JWT (HS256, signed with {@code PSP_JWT_SECRET}) that this service validates.
 *       Login is in steps (password, first-login password change, Authenticator code - MFA); each
 *       intermediate token allows only its own step, only the last one carries the role.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** Certificate CNs of the PSP services that may call the internal API. */
    static final Set<String> INTERNAL_CLIENTS = Set.of(
            "transaction-service", "notification-service", "status-check-service",
            "card-plugin", "qr-plugin", "paypal-plugin", "crypto-plugin");

    @Bean
    @Order(1)
    SecurityFilterChain internalApi(HttpSecurity http) throws Exception {
        return http
                .securityMatcher("/internal/**")
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .x509(x509 -> x509
                        .x509PrincipalExtractor(new SubjectX500PrincipalExtractor())
                        .userDetailsService(internalServices()))
                .authorizeHttpRequests(auth -> auth.anyRequest().hasRole("INTERNAL"))
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain dashboardApi(HttpSecurity http) throws Exception {
        return http
                // Stateless REST API with bearer tokens (no cookies) - CSRF protection is not applicable
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .oauth2ResourceServer(o -> o.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/api/clients/ping").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        // login steps: each intermediate token allows only its own step (see AuthStep)
                        .requestMatchers("/api/auth/change-password")
                        .hasAnyAuthority(AuthStep.PASSWORD_CHANGE.name(), "ROLE_SUPER_ADMIN", "ROLE_CLIENT")
                        .requestMatchers("/api/auth/mfa/setup", "/api/auth/mfa/confirm")
                        .hasAuthority(AuthStep.MFA_SETUP.name())
                        .requestMatchers("/api/auth/mfa/verify").hasAuthority(AuthStep.MFA_VERIFY.name())
                        .requestMatchers("/api/auth/me").authenticated()
                        .requestMatchers("/api/admin/**").hasRole("SUPER_ADMIN")
                        .requestMatchers("/api/clients/**").hasRole("CLIENT")
                        .anyRequest().denyAll())
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .build();
    }

    /**
     * Users of the internal API: PSP services identified by their certificate.
     * Being a bean, it also stops Spring Boot from generating a default user and logging its password.
     */
    @Bean
    UserDetailsService internalServices() {
        return commonName -> {
            if (!INTERNAL_CLIENTS.contains(commonName)) {
                throw new UsernameNotFoundException("Client certificate not allowed: " + commonName);
            }
            // X.509 authentication does not use a password
            return User.withUsername(commonName).password("N/A").roles("INTERNAL").build();
        };
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecretKey jwtKey(@Value("${psp.jwt.secret}") String secret) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("PSP_JWT_SECRET must be at least 32 characters long");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    JwtEncoder jwtEncoder(SecretKey jwtKey) {
        return NimbusJwtEncoder.withSecretKey(jwtKey).build();
    }

    @Bean
    JwtDecoder jwtDecoder(SecretKey jwtKey) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtKey).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(TokenService.ISSUER));
        return decoder;
    }

    /** Authorities come from the token's "authorities" claim as they are (ROLE_..., PASSWORD_CHANGE). */
    private static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName(TokenService.AUTHORITIES_CLAIM);
        authorities.setAuthorityPrefix("");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }
}
