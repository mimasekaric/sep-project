package com.sep.parkingservice.zone;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;

/**
 * A zone with its rules and price list, as shown to the user.
 */
public record ZoneResponse(Long id, String name, String currency, int minDurationMinutes, int maxDurationMinutes,
                           int maxExtensions, List<TariffResponse> tariffs) {

    public record TariffResponse(String days, LocalTime timeFrom, LocalTime timeTo, BigDecimal pricePerHour) {
    }

    public static ZoneResponse from(ParkingZone zone, List<Tariff> tariffs) {
        List<TariffResponse> tariffResponses = tariffs.stream()
                .map(t -> new TariffResponse(t.getDays(), t.getTimeFrom(), t.getTimeTo(), t.getPricePerHour()))
                .toList();
        return new ZoneResponse(zone.getId(), zone.getName(), zone.getCurrency(), zone.getMinDurationMinutes(),
                zone.getMaxDurationMinutes(), zone.getMaxExtensions(), tariffResponses);
    }
}
