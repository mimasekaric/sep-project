package com.sep.clientservice.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.OptionalLong;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.sep.clientservice.auth.AuthDtos.ChangePasswordRequest;
import com.sep.clientservice.auth.AuthDtos.CurrentUserView;
import com.sep.clientservice.auth.AuthDtos.LoginRequest;
import com.sep.clientservice.auth.AuthDtos.LoginResponse;
import com.sep.clientservice.auth.AuthDtos.MfaSetupResponse;
import com.sep.clientservice.common.ApiException;
import com.sep.clientservice.common.Audit;
import com.sep.clientservice.common.FieldEncryption;
import com.sep.clientservice.common.Secrets;
import com.sep.clientservice.user.PspUser;
import com.sep.clientservice.user.PspUserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Login of PSP Dashboard users, in steps (see {@link AuthStep}):
 * password -> [password change on the first login (spec)] -> Authenticator code (MFA, PCI DSS 8.4) -> session.
 * <ul>
 *   <li>PCI DSS 8.3.4: wrong passwords AND wrong MFA codes share one counter; after {@link #MAX_FAILED_ATTEMPTS}
 *       the account is locked for {@link #LOCK_DURATION}. The counter is reset only when the whole login succeeds,
 *       so knowing the password does not allow unlimited guessing of codes.</li>
 *   <li>The same error for an unknown user and a wrong password; an unknown user still costs one BCrypt check,
 *       so the response time does not reveal which usernames exist.</li>
 *   <li>A TOTP code is accepted only once (replay protection) and the TOTP secret is stored encrypted.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    static final int MAX_FAILED_ATTEMPTS = 5;
    static final Duration LOCK_DURATION = Duration.ofMinutes(30);
    static final String MFA_ISSUER = "PSP Dashboard";
    private static final String INVALID_CREDENTIALS = "Invalid username or password";
    /** BCrypt hash of a random value, compared against when the user does not exist. */
    private static final String DUMMY_HASH = new BCryptPasswordEncoder().encode(Secrets.randomToken(16));

    private final PspUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;
    private final FieldEncryption encryption;

    /** A failed attempt is stored even though the method ends with an exception. */
    @Transactional(noRollbackFor = ApiException.class)
    public LoginResponse login(LoginRequest request) {
        PspUser user = users.findByUsername(request.username()).orElse(null);
        if (user == null) {
            passwordEncoder.matches(request.password(), DUMMY_HASH);
            Audit.failure("user-login", request.username(), "unknown user");
            throw new ApiException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS);
        }
        ensureNotLocked(user, "user-login");
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            registerFailure(user, "user-login", "wrong password");
            throw new ApiException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS);
        }
        AuthStep next = user.isMustChangePassword() ? AuthStep.PASSWORD_CHANGE : mfaStep(user);
        Audit.success("user-login-password", user.getUsername(), "auth.next_step", next.name());
        return response(user, next);
    }

    /**
     * @param fullSession true when called from a logged-in session (voluntary change): the session continues;
     *                    false on the forced first-login change: the MFA step follows
     */
    @Transactional
    public LoginResponse changePassword(String username, ChangePasswordRequest request, boolean fullSession) {
        PspUser user = findUser(username);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            Audit.failure("password-change", username, "wrong current password");
            throw ApiException.badRequest("The current password is not correct");
        }
        PasswordPolicy.validate(request.newPassword(), username);
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("The new password must be different from the current one");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        Audit.success("password-change", username);
        return response(user, fullSession ? AuthStep.AUTHENTICATED : mfaStep(user));
    }

    /** Creates (or recreates, until confirmed) the TOTP secret and returns the pairing QR code. */
    @Transactional
    public MfaSetupResponse startMfaSetup(String username) {
        PspUser user = findUser(username);
        if (user.isMfaEnabled()) {
            throw ApiException.conflict("MFA is already set up");
        }
        String secret = Totp.newSecret();
        user.setMfaSecretEnc(encryption.encrypt(secret));
        user.setMfaLastStep(null);
        String uri = Totp.otpauthUri(MFA_ISSUER, user.getUsername(), secret);
        Audit.success("mfa-setup-start", username);
        return new MfaSetupResponse(QrCodes.svgDataUri(uri), secret, uri);
    }

    /** First valid code from the app: MFA is on and the login is complete. */
    @Transactional(noRollbackFor = ApiException.class)
    public LoginResponse confirmMfaSetup(String username, String code) {
        PspUser user = findUser(username);
        ensureNotLocked(user, "mfa-setup-confirm");
        if (user.isMfaEnabled()) {
            throw ApiException.conflict("MFA is already set up");
        }
        if (user.getMfaSecretEnc() == null) {
            throw ApiException.badRequest("Start the MFA setup first");
        }
        checkCode(user, code, "mfa-setup-confirm");
        user.setMfaEnabled(true);
        return complete(user, "mfa-setup-confirm");
    }

    @Transactional(noRollbackFor = ApiException.class)
    public LoginResponse verifyMfa(String username, String code) {
        PspUser user = findUser(username);
        ensureNotLocked(user, "mfa-verify");
        if (!user.isMfaEnabled()) {
            throw ApiException.badRequest("MFA is not set up");
        }
        checkCode(user, code, "mfa-verify");
        return complete(user, "mfa-verify");
    }

    @Transactional(readOnly = true)
    public CurrentUserView currentUser(String username) {
        return view(findUser(username));
    }

    private void checkCode(PspUser user, String code, String action) {
        String secret = encryption.decrypt(user.getMfaSecretEnc());
        OptionalLong step = Totp.verify(secret, code, Instant.now().getEpochSecond(), user.getMfaLastStep());
        if (step.isEmpty()) {
            registerFailure(user, action, "wrong or already used code");
            throw new ApiException(HttpStatus.UNAUTHORIZED, "The code is not valid. Enter the current code from the app.");
        }
        user.setMfaLastStep(step.getAsLong());
    }

    /** The whole login succeeded: only now the failure counter is reset. */
    private LoginResponse complete(PspUser user, String action) {
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        Audit.success(action, user.getUsername(), "user.roles", user.getRole().name());
        Audit.success("user-login", user.getUsername(), "user.roles", user.getRole().name());
        return response(user, AuthStep.AUTHENTICATED);
    }

    private void ensureNotLocked(PspUser user, String action) {
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(Instant.now())) {
            Audit.failure(action, user.getUsername(), "account locked");
            throw new ApiException(HttpStatus.LOCKED,
                    "The account is locked after too many failed attempts. Try again later or contact the administrator.");
        }
    }

    private void registerFailure(PspUser user, String action, String reason) {
        Instant now = Instant.now();
        users.registerFailedLogin(user.getId(), now, MAX_FAILED_ATTEMPTS, now.plus(LOCK_DURATION));
        Audit.failure(action, user.getUsername(), reason);
    }

    private static AuthStep mfaStep(PspUser user) {
        return user.isMfaEnabled() ? AuthStep.MFA_VERIFY : AuthStep.MFA_SETUP;
    }

    private LoginResponse response(PspUser user, AuthStep step) {
        TokenService.IssuedToken token = tokens.issue(user, step);
        return new LoginResponse(token.value(), token.expiresAt(), step, view(user));
    }

    private static CurrentUserView view(PspUser user) {
        return new CurrentUserView(
                user.getUsername(),
                user.getRole().name(),
                user.getClient() == null ? null : user.getClient().getId(),
                user.getClient() == null ? null : user.getClient().getName(),
                user.isMustChangePassword(),
                user.isMfaEnabled());
    }

    private PspUser findUser(String username) {
        return users.findByUsername(username)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "The user no longer exists"));
    }
}
