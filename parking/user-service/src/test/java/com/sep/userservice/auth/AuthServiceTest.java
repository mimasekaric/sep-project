package com.sep.userservice.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import com.sep.userservice.audit.AuditLog;
import com.sep.userservice.user.AppUser;
import com.sep.userservice.user.AppUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

class AuthServiceTest {

    private final AppUserRepository users = mock(AppUserRepository.class);
    private final TokenService tokenService = mock(TokenService.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4); // low cost = fast tests
    private final AuthService service = new AuthService(users, encoder, tokenService, mock(AuditLog.class));
    private AppUser user;

    @BeforeEach
    void setUp() {
        user = new AppUser();
        user.setId(1L);
        user.setEmail("marko@example.com");
        user.setPasswordHash(encoder.encode("Password123!"));
        when(users.findByEmail("marko@example.com")).thenReturn(Optional.of(user));
        when(tokenService.issue(user)).thenReturn(new TokenResponse("token", "Bearer", 900));
    }

    private HttpStatus loginStatus(String password) {
        try {
            service.login(new LoginRequest("marko@example.com", password));
            return HttpStatus.OK;
        } catch (ResponseStatusException e) {
            return HttpStatus.valueOf(e.getStatusCode().value());
        }
    }

    @Test
    void correctPasswordReturnsToken() {
        user.setFailedLoginAttempts(3);

        assertThat(service.login(new LoginRequest("Marko@Example.com", "Password123!")).accessToken())
                .isEqualTo("token");
        assertThat(user.getFailedLoginAttempts()).isZero();
    }

    @Test
    void wrongPasswordIsRejectedAndCounted() {
        assertThat(loginStatus("wrong")).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(user.getFailedLoginAttempts()).isEqualTo(1);
    }

    @Test
    void tenWrongPasswordsLockTheAccount() {
        for (int i = 0; i < 10; i++) {
            loginStatus("wrong");
        }
        assertThat(user.getLockedUntil()).isAfter(Instant.now());
        // even the correct password is rejected now
        assertThat(loginStatus("Password123!")).isEqualTo(HttpStatus.LOCKED);
    }

    @Test
    void expiredLockAllowsLoginAgain() {
        user.setLockedUntil(Instant.now().minusSeconds(1));

        assertThat(loginStatus("Password123!")).isEqualTo(HttpStatus.OK);
    }

    @Test
    void registerRejectsExistingEmail() {
        assertThatThrownBy(() -> service.register(
                new RegisterRequest("MARKO@example.com", "Secret123456", "Marko", "Markovic")))
                .isInstanceOf(ResponseStatusException.class);
    }
}
