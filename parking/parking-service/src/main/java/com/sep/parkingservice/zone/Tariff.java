package com.sep.parkingservice.zone;

import java.math.BigDecimal;
import java.time.LocalTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Price of a zone for a day/time interval (also defines the charging hours).
 */
@Entity
@Table(name = "tariff")
@Getter
@Setter
@NoArgsConstructor
public class Tariff {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "zone_id")
    private ParkingZone zone;

    /** Days the tariff applies to, e.g. MON-FRI. */
    @Column(nullable = false)
    private String days;

    @Column(nullable = false)
    private LocalTime timeFrom;

    @Column(nullable = false)
    private LocalTime timeTo;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal pricePerHour;
}
