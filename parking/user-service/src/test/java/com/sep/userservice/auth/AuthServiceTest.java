package com.sep.userservice.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import com.sep.userservice.audit.AuditLog;
import com.sep.userservice.auth.AuthExceptions.AccountLockedException;
import com.sep.userservice.auth.AuthExceptions.EmailAlreadyRegisteredException;
import com.sep.userservice.auth.AuthExceptions.InvalidCredentialsException;
import com.sep.userservice.user.AppUser;
import com.sep.userservice.user.AppUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-04T10:00:00Z");
    private static final String PASSWORD = "Password123!";

    private final AppUserRepository users = mock(AppUserRepository.class);
    private final TokenService tokenService = mock(TokenService.class);
    private final AuditLog audit = mock(AuditLog.class);
    // cost 4 keeps the tests fast
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private AuthService service;
    private AppUser user;

    @BeforeEach
    void setUp() {
        service = new AuthService(users, encoder, tokenService, audit, Clock.fixed(NOW, ZoneOffset.UTC));
        user = new AppUser();
        user.setId(7L);
        user.setEmail("marko@example.com");
        user.setPasswordHash(encoder.encode(PASSWORD));
        user.setFirstName("Marko");
        user.setLastName("Markovic");
        when(users.findByEmail("marko@example.com")).thenReturn(Optional.of(user));
        when(tokenService.issue(user)).thenReturn(new TokenResponse("token", "Bearer", 900));
    }

    @Test
    void loginWithCorrectPasswordReturnsTokenAndResetsCounter() {
        user.setFailedLoginAttempts(3);

        TokenResponse response = service.login(new LoginRequest(" Marko@Example.COM ", PASSWORD), "10.0.0.1");

        assertThat(response.accessToken()).isEqualTo("token");
        assertThat(user.getFailedLoginAttempts()).isZero();
        verify(audit).success("user-login", 7L, "10.0.0.1");
    }

    @Test
    void wrongPasswordIncrementsCounter() {
        assertThatThrownBy(() -> service.login(new LoginRequest("marko@example.com", "wrong-password1"), "ip"))
                .isInstanceOf(InvalidCredentialsException.class);

        assertThat(user.getFailedLoginAttempts()).isEqualTo(1);
        assertThat(user.getLockedUntil()).isNull();
    }

    @Test
    void tenthFailedLoginLocksAccountFor30Minutes() {
        user.setFailedLoginAttempts(AuthService.MAX_FAILED_ATTEMPTS - 1);

        assertThatThrownBy(() -> service.login(new LoginRequest("marko@example.com", "wrong-password1"), "ip"))
                .isInstanceOf(InvalidCredentialsException.class);

        assertThat(user.getLockedUntil()).isEqualTo(NOW.plus(AuthService.LOCK_DURATION));
        verify(audit).failure("user-lock", 7L, "ip", "too many failed logins");
    }

    @Test
    void lockedAccountRejectsEvenTheCorrectPassword() {
        user.setLockedUntil(NOW.plusSeconds(60));

        assertThatThrownBy(() -> service.login(new LoginRequest("marko@example.com", PASSWORD), "ip"))
                .isInstanceOf(AccountLockedException.class);
        verify(tokenService, never()).issue(any());
    }

    @Test
    void expiredLockAllowsLogin() {
        user.setLockedUntil(NOW.minusSeconds(1));

        assertThat(service.login(new LoginRequest("marko@example.com", PASSWORD), "ip").accessToken())
                .isEqualTo("token");
        assertThat(user.getLockedUntil()).isNull();
    }

    @Test
    void unknownEmailGivesTheSameErrorAsWrongPassword() {
        when(users.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("nobody@example.com", PASSWORD), "ip"))
                .isInstanceOf(InvalidCredentialsException.class);
        verify(audit).failure(eq("user-login"), isNull(), eq("ip"), anyString());
    }

    @Test
    void registerStoresNormalizedEmailAndBcryptHash() {
        when(users.findByEmail("new@example.com")).thenReturn(Optional.empty());
        when(users.saveAndFlush(any(AppUser.class))).thenAnswer(inv -> {
            AppUser saved = inv.getArgument(0);
            saved.setId(42L);
            return saved;
        });

        AppUser saved = service.register(
                new RegisterRequest(" New@Example.com", "Secret123456", " Ana ", "Anic"), "ip");

        assertThat(saved.getEmail()).isEqualTo("new@example.com");
        assertThat(saved.getFirstName()).isEqualTo("Ana");
        assertThat(saved.getPasswordHash()).startsWith("$2").doesNotContain("Secret123456");
        assertThat(encoder.matches("Secret123456", saved.getPasswordHash())).isTrue();
        assertThat(saved.getMinutesBeforeExpiry()).isEqualTo(5);
    }

    @Test
    void registerRejectsExistingEmail() {
        assertThatThrownBy(() -> service.register(
                new RegisterRequest("MARKO@example.com", "Secret123456", "M", "M"), "ip"))
                .isInstanceOf(EmailAlreadyRegisteredException.class);
    }
}
