package com.sep.userservice.user;

import java.time.Instant;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A registered user of the online parking system.
 */
@Entity
@Table(name = "app_user")
@Getter
@Setter
@NoArgsConstructor
public class AppUser {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Always stored in lower case (see {@code AuthService#normalizeEmail}). */
    @Column(nullable = false, unique = true)
    private String email;

    /** BCrypt hash - the password itself is never stored or logged. */
    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String firstName;

    @Column(nullable = false)
    private String lastName;

    /** Minutes before the parking expires when the user is notified (spec default: 5). */
    @Column(nullable = false)
    private int minutesBeforeExpiry = 5;

    /** Consecutive failed logins since the last successful one (PCI DSS 8.3.4). */
    @Column(nullable = false)
    private int failedLoginAttempts;

    /** The account rejects logins until this moment; {@code null} = not locked. */
    private Instant lockedUntil;

    public boolean isLocked(Instant now) {
        return lockedUntil != null && lockedUntil.isAfter(now);
    }
}
