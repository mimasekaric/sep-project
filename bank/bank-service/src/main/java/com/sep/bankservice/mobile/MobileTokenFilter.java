package com.sep.bankservice.mobile;

import java.io.IOException;
import java.util.List;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Reads "Authorization: Bearer <token>" on /api/mobile/** and, if the token is a valid login, marks the request as
 * that bank customer (principal = customer id). Not a @Component: it is added only to the mobile security chain.
 */
public class MobileTokenFilter extends OncePerRequestFilter {

    private final MobileAuthService authService;

    public MobileTokenFilter(MobileAuthService authService) {
        this.authService = authService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            authService.customerOf(header.substring(7)).ifPresent(customerId ->
                SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                    customerId, null, List.of(new SimpleGrantedAuthority("ROLE_MOBILE")))));
        }
        chain.doFilter(request, response);
    }
}
