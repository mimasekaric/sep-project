package com.sep.clientservice.auth;

import java.time.Instant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request and response bodies of {@code /api/auth}. */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank @Size(max = 100) String username,
            @NotBlank @Size(max = 128) String password) {
    }

    public record ChangePasswordRequest(
            @NotBlank @Size(max = 128) String currentPassword,
            @NotBlank @Size(max = 128) String newPassword) {
    }

    public record MfaCodeRequest(
            @NotBlank @Pattern(regexp = "^\\d{6}$", message = "must be the 6-digit code from the Authenticator app")
            String code) {
    }

    /**
     * @param step  what the user must do next; the token allows only that ({@code AUTHENTICATED} = full access)
     * @param token bearer token for the next request
     */
    public record LoginResponse(
            String token,
            Instant expiresAt,
            AuthStep step,
            CurrentUserView user) {
    }

    /**
     * Pairing data for the Authenticator app. The secret is shown only during the setup.
     *
     * @param qrCode    {@code data:image/svg+xml;base64,...} of the otpauth URI
     * @param secret    the same secret in Base32, for typing it in by hand
     */
    public record MfaSetupResponse(String qrCode, String secret, String otpauthUri) {
    }

    /** @param clientId null for the super admin */
    public record CurrentUserView(
            String username,
            String role,
            Long clientId,
            String clientName,
            boolean mustChangePassword,
            boolean mfaEnabled) {
    }
}
