package com.sep.clientservice.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.sep.clientservice.user.PspUser;

import lombok.RequiredArgsConstructor;

/**
 * Issues the tokens of the PSP Dashboard.
 * <ul>
 *   <li>{@link AuthStep#AUTHENTICATED}: authority {@code ROLE_<role>}, 15 minutes (PCI DSS 8.2.8: re-authentication
 *       after at most 15 minutes of inactivity); there is no refresh token, the user logs in again.</li>
 *   <li>Intermediate steps: only the step's authority (e.g. {@code MFA_VERIFY}), 5 minutes.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class TokenService {

    public static final String ISSUER = "psp-client-service";
    public static final String AUTHORITIES_CLAIM = "authorities";
    public static final String CLIENT_ID_CLAIM = "clientId";
    static final Duration SESSION_LIFETIME = Duration.ofMinutes(15);
    static final Duration STEP_LIFETIME = Duration.ofMinutes(5);

    private final JwtEncoder encoder;

    public IssuedToken issue(PspUser user, AuthStep step) {
        Instant now = Instant.now();
        boolean authenticated = step == AuthStep.AUTHENTICATED;
        Instant expiresAt = now.plus(authenticated ? SESSION_LIFETIME : STEP_LIFETIME);
        List<String> authorities = List.of(authenticated ? "ROLE_" + user.getRole().name() : step.name());

        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(user.getUsername())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim("role", user.getRole().name())
                .claim(AUTHORITIES_CLAIM, authorities);
        if (user.getClient() != null) {
            claims.claim(CLIENT_ID_CLAIM, user.getClient().getId());
        }

        String token = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims.build())).getTokenValue();
        return new IssuedToken(token, expiresAt);
    }

    public record IssuedToken(String value, Instant expiresAt) {
    }
}
