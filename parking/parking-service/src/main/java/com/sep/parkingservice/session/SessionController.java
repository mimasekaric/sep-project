package com.sep.parkingservice.session;

import java.time.Instant;
import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/parking/sessions")
@RequiredArgsConstructor
public class SessionController {

    private final ParkingSessionRepository sessions;

    /** Sessions that are still running, with their end time (spec: active sessions and remaining time). */
    @GetMapping("/active")
    @Transactional(readOnly = true)
    public List<SessionResponse> active(@AuthenticationPrincipal Jwt jwt) {
        return sessions.findByVehicleUserIdAndEndTimeAfterOrderByEndTime(Long.valueOf(jwt.getSubject()), Instant.now())
                .stream().map(SessionResponse::from).toList();
    }

    /** All sessions of the user, newest first (spec: parking history). */
    @GetMapping
    @Transactional(readOnly = true)
    public List<SessionResponse> history(@AuthenticationPrincipal Jwt jwt) {
        return sessions.findByVehicleUserIdOrderByStartTimeDesc(Long.valueOf(jwt.getSubject()))
                .stream().map(SessionResponse::from).toList();
    }
}
