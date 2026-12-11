package com.sep.clientservice.auth;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sep.clientservice.auth.AuthDtos.ChangePasswordRequest;
import com.sep.clientservice.auth.AuthDtos.CurrentUserView;
import com.sep.clientservice.auth.AuthDtos.LoginRequest;
import com.sep.clientservice.auth.AuthDtos.LoginResponse;
import com.sep.clientservice.auth.AuthDtos.MfaCodeRequest;
import com.sep.clientservice.auth.AuthDtos.MfaSetupResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Login of PSP Dashboard users (super admin and client administrators). Which endpoint a token may call is
 * decided by its step authority, see SecurityConfig and {@link AuthStep}.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    /** Forced change ({@code PASSWORD_CHANGE} token) or voluntary change from a logged-in session. */
    @PostMapping("/change-password")
    public LoginResponse changePassword(@AuthenticationPrincipal Jwt jwt,
                                        @Valid @RequestBody ChangePasswordRequest request) {
        List<String> authorities = jwt.getClaimAsStringList(TokenService.AUTHORITIES_CLAIM);
        boolean fullSession = !authorities.contains(AuthStep.PASSWORD_CHANGE.name());
        return authService.changePassword(jwt.getSubject(), request, fullSession);
    }

    @PostMapping("/mfa/setup")
    public MfaSetupResponse startMfaSetup(@AuthenticationPrincipal Jwt jwt) {
        return authService.startMfaSetup(jwt.getSubject());
    }

    @PostMapping("/mfa/confirm")
    public LoginResponse confirmMfaSetup(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody MfaCodeRequest request) {
        return authService.confirmMfaSetup(jwt.getSubject(), request.code());
    }

    @PostMapping("/mfa/verify")
    public LoginResponse verifyMfa(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody MfaCodeRequest request) {
        return authService.verifyMfa(jwt.getSubject(), request.code());
    }

    @GetMapping("/me")
    public CurrentUserView me(@AuthenticationPrincipal Jwt jwt) {
        return authService.currentUser(jwt.getSubject());
    }
}
