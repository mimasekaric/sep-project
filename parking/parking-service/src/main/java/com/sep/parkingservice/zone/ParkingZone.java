package com.sep.parkingservice.zone;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Parking zone / location with its duration and extension rules.
 */
@Entity
@Table(name = "parking_zone")
@Getter
@Setter
@NoArgsConstructor
public class ParkingZone {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    /** ISO 4217 code, e.g. RSD. */
    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false)
    private int minDurationMinutes;

    @Column(nullable = false)
    private int maxDurationMinutes;

    /** Maximum number of extensions of one session; 0 = extension not allowed in this zone. */
    @Column(nullable = false)
    private int maxExtensions;
}
