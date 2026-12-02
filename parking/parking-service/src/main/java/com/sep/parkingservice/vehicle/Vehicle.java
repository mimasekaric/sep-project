package com.sep.parkingservice.vehicle;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A vehicle (license plate) saved by a user.
 */
@Entity
@Table(name = "vehicle")
@Getter
@Setter
@NoArgsConstructor
public class Vehicle {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** app_user.id in user-service (no foreign key across databases). */
    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private String licensePlate;
}
