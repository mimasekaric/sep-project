package com.sep.userservice.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import com.sep.userservice.audit.AuditLog;
import com.sep.userservice.auth.AuthExceptions.AccountLockedException;
import com.sep.userservice.auth.AuthExceptions.EmailAlreadyRegisteredException;
import com.sep.userservice.auth.AuthExceptions.InvalidCredentialsException;
import com.sep.userservice.user.AppUser;
import com.sep.userservice.user.AppUserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    /** PCI DSS 8.3.4: lock after at most 10 failed attempts, for at least 30 minutes. */
    static final int MAX_FAILED_ATTEMPTS = 10;
    static final Duration LOCK_DURATION = Duration.ofMinutes(30);

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final AuditLog audit;
    private final Clock clock;

    /**
     * BCrypt hash of a random value. Checked when the email is unknown, so the response time does not reveal
     * whether an account exists.
     */
    private final String dummyHash;

    public AuthService(AppUserRepository users, PasswordEncoder passwordEncoder, TokenService tokenService,
                       AuditLog audit, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.audit = audit;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public AppUser register(RegisterRequest request, String sourceIp) {
        String email = normalizeEmail(request.email());
        if (users.findByEmail(email).isPresent()) {
            audit.failure("user-register", null, sourceIp, "email already registered");
            throw new EmailAlreadyRegisteredException();
        }
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFirstName(request.firstName().strip());
        user.setLastName(request.lastName().strip());
        try {
            user = users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // two registrations with the same email at the same moment - the UNIQUE constraint decides
            throw new EmailAlreadyRegisteredException();
        }
        audit.success("user-register", user.getId(), sourceIp);
        return user;
    }

    /**
     * The failed-attempt counter must be saved even though the login fails, so this transaction is not rolled
     * back for {@link InvalidCredentialsException}.
     */
    @Transactional(noRollbackFor = {InvalidCredentialsException.class, AccountLockedException.class})
    public TokenResponse login(LoginRequest request, String sourceIp) {
        Instant now = clock.instant();
        Optional<AppUser> found = users.findByEmail(normalizeEmail(request.email()));
        if (found.isEmpty()) {
            passwordEncoder.matches(request.password(), dummyHash);
            audit.failure("user-login", null, sourceIp, "unknown email");
            throw new InvalidCredentialsException();
        }
        AppUser user = found.get();
        if (user.isLocked(now)) {
            audit.failure("user-login", user.getId(), sourceIp, "account locked");
            throw new AccountLockedException(minutesLeft(now, user.getLockedUntil()));
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            user.setFailedLoginAttempts(user.getFailedLoginAttempts() + 1);
            if (user.getFailedLoginAttempts() >= MAX_FAILED_ATTEMPTS) {
                user.setFailedLoginAttempts(0);
                user.setLockedUntil(now.plus(LOCK_DURATION));
                audit.failure("user-lock", user.getId(), sourceIp, "too many failed logins");
            }
            audit.failure("user-login", user.getId(), sourceIp, "wrong password");
            throw new InvalidCredentialsException();
        }
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        audit.success("user-login", user.getId(), sourceIp);
        return tokenService.issue(user);
    }

    static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private static long minutesLeft(Instant now, Instant until) {
        return Math.max(1, (Duration.between(now, until).toSeconds() + 59) / 60);
    }
}
