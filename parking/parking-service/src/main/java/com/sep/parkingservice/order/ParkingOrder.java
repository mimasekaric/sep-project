package com.sep.parkingservice.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;

import com.sep.parkingservice.session.ParkingSession;
import com.sep.parkingservice.vehicle.Vehicle;
import com.sep.parkingservice.zone.ParkingZone;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A parking purchase (new parking or an extension) that is paid through the PSP.
 */
@Entity
@Table(name = "parking_order")
@Getter
@Setter
@NoArgsConstructor
public class ParkingOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** MERCHANT_ORDER_ID sent to the PSP. */
    @Column(nullable = false, unique = true)
    private UUID merchantOrderId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id")
    private Vehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "zone_id")
    private ParkingZone zone;

    /** Extension: the extended session. New parking: set when the session is activated. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id")
    private ParkingSession session;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderType type;

    @Column(nullable = false)
    private int durationMinutes;

    /** Price locked when the order is created - the same amount is sent to the PSP (spec case 1). */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    private String globalTransactionId;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
