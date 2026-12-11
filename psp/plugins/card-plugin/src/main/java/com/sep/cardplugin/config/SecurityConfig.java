package com.sep.cardplugin.config;

import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.preauth.x509.SubjectX500PrincipalExtractor;

/**
 * Card plug-in security: every caller authenticates with its TLS client certificate (mTLS), signed by our CA.
 * <ul>
 *   <li>{@code /api/plugin/**} - only transaction-service (start a payment).</li>
 *   <li>{@code /api/card/callback} - only the bank (final status). Nobody else can mark a payment as paid.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** Certificate CN -> role. */
    static final Map<String, String> CLIENTS = Map.of(
        "transaction-service", "PSP_CORE",
        "bank-service", "BANK");

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .x509(x509 -> x509
                .x509PrincipalExtractor(new SubjectX500PrincipalExtractor())
                .userDetailsService(certificateClients()))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health/**").permitAll()
                .requestMatchers("/api/plugin/**").hasRole("PSP_CORE")
                .requestMatchers("/api/card/callback").hasRole("BANK")
                .anyRequest().denyAll())
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .build();
    }

    /** The only callers of the plug-in, identified by the CN of their certificate (no passwords). */
    @Bean
    UserDetailsService certificateClients() {
        return commonName -> {
            String role = CLIENTS.get(commonName);
            if (role == null) {
                throw new UsernameNotFoundException("Client certificate not allowed: " + commonName);
            }
            return User.withUsername(commonName).password("N/A").roles(role).build();
        };
    }
}
