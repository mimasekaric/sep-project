package com.sep.parkingservice.session;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ParkingSessionRepository extends JpaRepository<ParkingSession, Long> {

    /** Parking history of a user (newest first). */
    List<ParkingSession> findByVehicleUserIdOrderByStartTimeDesc(Long userId);

    /** Sessions that have not ended yet. */
    List<ParkingSession> findByVehicleUserIdAndEndTimeAfterOrderByEndTime(Long userId, Instant now);

    /** Does the vehicle already have a running parking in this zone? */
    boolean existsByVehicleIdAndZoneIdAndEndTimeAfter(Long vehicleId, Long zoneId, Instant now);
}
