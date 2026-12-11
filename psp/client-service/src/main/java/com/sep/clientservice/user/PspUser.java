package com.sep.clientservice.user;

import java.time.Instant;

import com.sep.clientservice.client.Client;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A user of the PSP Dashboard (super admin or a client's administrator).
 */
@Entity
@Table(name = "psp_user")
@Getter
@Setter
@NoArgsConstructor
public class PspUser {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Null for the super admin. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "client_id")
    private Client client;

    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PspRole role;

    /** Encrypted TOTP secret (Authenticator app); null until MFA is set up. */
    @Column(length = 512)
    private String mfaSecretEnc;

    /** True once the user confirmed the TOTP secret with a valid code. */
    @Column(nullable = false)
    private boolean mfaEnabled;

    /** Last accepted TOTP time step; a code is accepted only once. */
    private Long mfaLastStep;

    /** New clients must change the password on first login (spec). */
    @Column(nullable = false)
    private boolean mustChangePassword = true;

    /** PCI DSS 8.3.4 - lock the account after repeated failed logins. */
    @Column(nullable = false)
    private int failedLoginAttempts;

    private Instant lockedUntil;
}
