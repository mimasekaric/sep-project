package com.sep.bankservice.mobile;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A logged-in mobile app user (V2__mobile_session.sql). The token itself is never stored, only its hash. */
@Entity
@Table(name = "mobile_session")
@Getter
@Setter
@NoArgsConstructor
public class MobileSession {

    @Id
    private String tokenHash;

    @Column(nullable = false)
    private Long customerId;

    @Column(nullable = false)
    private Instant expiresAt;
}
