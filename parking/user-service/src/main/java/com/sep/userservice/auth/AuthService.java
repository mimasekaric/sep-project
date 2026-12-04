package com.sep.userservice.auth;

import java.time.Duration;
import java.time.Instant;

import com.sep.userservice.audit.AuditLog;
import com.sep.userservice.user.AppUser;
import com.sep.userservice.user.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AuthService {

    /** PCI DSS 8.3.4: lock the account after 10 failed logins, for 30 minutes. */
    static final int MAX_FAILED_ATTEMPTS = 10;
    static final Duration LOCK_DURATION = Duration.ofMinutes(30);

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final AuditLog audit;

    @Transactional
    public AppUser register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (users.findByEmail(email).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
        }
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user = users.save(user);
        audit.success("user-register", user.getId());
        return user;
    }

    /**
     * A failed login still has to save the increased counter, so the transaction is not rolled back
     * when the login is rejected.
     */
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public TokenResponse login(LoginRequest request) {
        AppUser user = users.findByEmail(request.email().trim().toLowerCase()).orElse(null);
        if (user == null) {
            audit.failure("user-login", null, "unknown email");
            throw invalidCredentials();
        }
        if (user.isLocked()) {
            audit.failure("user-login", user.getId(), "account locked");
            throw new ResponseStatusException(HttpStatus.LOCKED, "Too many failed logins, try again later");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            user.setFailedLoginAttempts(user.getFailedLoginAttempts() + 1);
            if (user.getFailedLoginAttempts() >= MAX_FAILED_ATTEMPTS) {
                user.setFailedLoginAttempts(0);
                user.setLockedUntil(Instant.now().plus(LOCK_DURATION));
                audit.failure("user-lock", user.getId(), "too many failed logins");
            }
            audit.failure("user-login", user.getId(), "wrong password");
            throw invalidCredentials();
        }
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        audit.success("user-login", user.getId());
        return tokenService.issue(user);
    }

    /** Same message for an unknown email and a wrong password, so nobody can check which emails exist. */
    private static ResponseStatusException invalidCredentials() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
    }
}
