package com.sep.parkingservice.session;

import java.time.Instant;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Trail of every status / end time change of a session (spec case 7).
 */
@Entity
@Table(name = "session_history")
@Getter
@Setter
@NoArgsConstructor
public class SessionHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id")
    private ParkingSession session;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SessionStatus status;

    @Column(nullable = false)
    private Instant endTime;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant changedAt;
}
