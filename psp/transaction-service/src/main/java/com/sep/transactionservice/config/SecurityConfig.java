package com.sep.transactionservice.config;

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
 * transaction-service security.
 * <ul>
 *   <li>{@code /internal/**} - only the payment plug-ins, identified by their TLS client certificate (mTLS, our CA).
 *       This is where a plug-in reports the bank's result, so nobody else can mark a transaction as paid
 *       (spec, Security: preventing unauthorized changes of the transaction status).</li>
 *   <li>{@code /api/**} - called through psp-gateway (merchant init and status check with the API key, the checkout
 *       page with the transaction's UUID); these endpoints check their callers themselves, as before.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** Certificate CNs of the plug-ins that may report payment results. */
    static final Set<String> PLUGINS = Set.of("card-plugin", "qr-plugin", "paypal-plugin", "crypto-plugin");

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .x509(x509 -> x509
                .x509PrincipalExtractor(new SubjectX500PrincipalExtractor())
                .userDetailsService(plugins()))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health/**", "/actuator/info", "/error").permitAll()
                .requestMatchers("/api/**").permitAll()
                .requestMatchers("/internal/**").hasRole("PLUGIN")
                .anyRequest().denyAll())
            .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .build();
    }

    /** The only certificate holders allowed on /internal/** (no passwords: the certificate is the identity). */
    @Bean
    UserDetailsService plugins() {
        return commonName -> {
            if (!PLUGINS.contains(commonName)) {
                throw new UsernameNotFoundException("Client certificate not allowed: " + commonName);
            }
            return User.withUsername(commonName).password("N/A").roles("PLUGIN").build();
        };
    }
}
