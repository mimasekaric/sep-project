package com.sep.parkingservice.zone;

import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/parking/zones")
@RequiredArgsConstructor
public class ZoneController {

    private final ParkingZoneRepository zones;
    private final TariffRepository tariffs;

    /** All zones with price, allowed duration and extension rules (spec: overview of zones). */
    @GetMapping
    @Transactional(readOnly = true)
    public List<ZoneResponse> all() {
        return zones.findAll().stream()
                .map(zone -> ZoneResponse.from(zone, tariffs.findByZoneId(zone.getId())))
                .toList();
    }
}
