package com.sep.bankservice.mobile;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Security of the mobile banking app API (/api/mobile/**). It comes before the bank's main SecurityConfig
 * (@Order(1)), which handles everything else. Login is open; everything else needs a valid login token.
 */
@Configuration
public class MobileSecurityConfig {

    @Bean
    @Order(1)
    SecurityFilterChain mobileApi(HttpSecurity http, MobileAuthService authService) throws Exception {
        return http
                .securityMatcher("/api/mobile/**")
                // no cookies are used (the token is sent in a header), so CSRF is not possible
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .addFilterBefore(new MobileTokenFilter(authService), UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/api/mobile/login").permitAll()
                        .anyRequest().hasRole("MOBILE"))
                .exceptionHandling(e -> e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .build();
    }
}
