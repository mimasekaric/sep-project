package com.sep.parkingservice.session;

import java.time.Instant;

/**
 * @param active true while the end time has not passed; the frontend counts down the remaining time from endTime
 */
public record SessionResponse(Long id, String zoneName, String licensePlate, Instant startTime, Instant endTime,
                              SessionStatus status, boolean active) {

    public static SessionResponse from(ParkingSession session) {
        return new SessionResponse(session.getId(), session.getZone().getName(),
                session.getVehicle().getLicensePlate(), session.getStartTime(), session.getEndTime(),
                session.getStatus(), session.getEndTime().isAfter(Instant.now()));
    }
}
