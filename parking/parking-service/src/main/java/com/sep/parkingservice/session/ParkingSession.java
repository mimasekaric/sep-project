package com.sep.parkingservice.session;

import java.time.Instant;

import com.sep.parkingservice.vehicle.Vehicle;
import com.sep.parkingservice.zone.ParkingZone;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A paid (active or expired) parking session.
 */
@Entity
@Table(name = "parking_session")
@Getter
@Setter
@NoArgsConstructor
public class ParkingSession {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id")
    private Vehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "zone_id")
    private ParkingZone zone;

    @Column(nullable = false)
    private Instant startTime;

    @Column(nullable = false)
    private Instant endTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SessionStatus status;

    @Column(nullable = false)
    private boolean notificationSent;

    /** Optimistic locking - concurrent extensions of the same session (spec case 6). */
    @Version
    private int version;
}
