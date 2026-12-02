package com.sep.bankservice.config;

import java.util.Set;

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
 * Bank security.
 * <ul>
 *   <li>{@code /api/psp/**} - called only by PSP plug-ins. They authenticate with their TLS client certificate
 *       (mTLS, spec: "autentikacija PSP-a pomocu sertifikata"). The certificate must be signed by our CA
 *       (server truststore) and its CN must be one of {@link #PSP_CLIENTS}.</li>
 *   <li>Everything else (payment form, mobile app) gets its own authentication later; for now it is closed.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** Certificate CNs that are allowed to call the PSP API of the bank. */
    static final Set<String> PSP_CLIENTS = Set.of("card-plugin", "qr-plugin");

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .x509(x509 -> x509
                        .x509PrincipalExtractor(new SubjectX500PrincipalExtractor())
                        .userDetailsService(pspClients()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/api/payment/ping").permitAll()
                        .requestMatchers("/api/psp/**").hasRole("PSP")
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .build();
    }

    /**
     * The only users of the bank's PSP API: PSP plug-ins identified by their certificate.
     * Being a bean, it also stops Spring Boot from generating a default user and logging its password.
     */
    @Bean
    UserDetailsService pspClients() {
        return commonName -> {
            if (!PSP_CLIENTS.contains(commonName)) {
                throw new UsernameNotFoundException("Client certificate not allowed: " + commonName);
            }
            // X.509 authentication does not use a password
            return User.withUsername(commonName).password("N/A").roles("PSP").build();
        };
    }
}
