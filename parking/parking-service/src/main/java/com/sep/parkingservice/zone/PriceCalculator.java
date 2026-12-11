package com.sep.parkingservice.zone;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import org.springframework.stereotype.Component;

/**
 * Calculates the price of parking from the zone's tariffs.
 * <p>
 * The parking time is checked minute by minute: a minute inside a tariff's days and hours costs pricePerHour / 60,
 * a minute outside every tariff (outside the charging hours) is free. So parking from 20:30 to 21:30 in a zone that
 * charges until 21:00 costs only half an hour.
 */
@Component
public class PriceCalculator {

    /** Tariff hours are local time in Serbia. */
    static final ZoneId ZONE = ZoneId.of("Europe/Belgrade");

    public BigDecimal calculate(List<Tariff> tariffs, Instant start, int durationMinutes) {
        ZonedDateTime startLocal = start.atZone(ZONE);
        BigDecimal sumOfHourlyPrices = BigDecimal.ZERO;
        for (int i = 0; i < durationMinutes; i++) {
            ZonedDateTime minute = startLocal.plusMinutes(i);
            for (Tariff tariff : tariffs) {
                if (applies(tariff, minute)) {
                    sumOfHourlyPrices = sumOfHourlyPrices.add(tariff.getPricePerHour());
                    break;
                }
            }
        }
        return sumOfHourlyPrices.divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }

    private static boolean applies(Tariff tariff, ZonedDateTime minute) {
        LocalTime time = minute.toLocalTime();
        return dayMatches(tariff.getDays(), minute.getDayOfWeek())
                && !time.isBefore(tariff.getTimeFrom())
                && time.isBefore(tariff.getTimeTo());
    }

    /** {@code days} is one day ("SAT") or a range ("MON-FRI"). */
    static boolean dayMatches(String days, DayOfWeek day) {
        String[] parts = days.split("-");
        DayOfWeek from = parseDay(parts[0]);
        DayOfWeek to = parts.length > 1 ? parseDay(parts[1]) : from;
        return day.getValue() >= from.getValue() && day.getValue() <= to.getValue();
    }

    /** "MON" → MONDAY */
    private static DayOfWeek parseDay(String shortName) {
        for (DayOfWeek day : DayOfWeek.values()) {
            if (day.name().startsWith(shortName.trim())) {
                return day;
            }
        }
        throw new IllegalArgumentException("Unknown day in tariff: " + shortName);
    }
}
