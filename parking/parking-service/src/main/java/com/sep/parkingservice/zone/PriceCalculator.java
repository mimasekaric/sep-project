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
 * Calculates the price and the end of parking from the zone's tariffs, like the parking in Belgrade and Novi Sad:
 * <p>
 * The user buys whole hours of CHARGED time. Paid minutes are used up only inside the charging hours (a tariff's days
 * and hours); time outside them is free and does not use up paid minutes. So 1 hour paid at 20:32 in a zone that
 * charges until 21:00 uses 28 minutes today, and the other 32 minutes continue at 07:00 on the next charging day
 * (the parking ends at 07:32).
 * <p>
 * Each charged minute costs pricePerHour / 60 of its tariff, so with one price the total is hours x price per hour.
 */
@Component
public class PriceCalculator {

    /** Tariff hours are local time in Serbia. */
    static final ZoneId ZONE = ZoneId.of("Europe/Belgrade");

    /** Safety limit: a zone always charges at least once a week, so 31 days is never reached with real tariffs. */
    private static final int MAX_MINUTES_TO_CHECK = 31 * 24 * 60;

    /** Price of the parking and the moment it ends. */
    public record Result(BigDecimal amount, Instant endTime) {
    }

    public Result calculate(List<Tariff> tariffs, Instant start, int paidMinutes) {
        ZonedDateTime minute = start.atZone(ZONE);
        int usedMinutes = 0;
        BigDecimal sumOfHourlyPrices = BigDecimal.ZERO;
        for (int i = 0; usedMinutes < paidMinutes; i++) {
            if (i > MAX_MINUTES_TO_CHECK) {
                throw new IllegalStateException("The zone has no charging hours");
            }
            Tariff tariff = tariffAt(tariffs, minute);
            if (tariff != null) { // a charged minute uses up one paid minute
                sumOfHourlyPrices = sumOfHourlyPrices.add(tariff.getPricePerHour());
                usedMinutes++;
            }
            minute = minute.plusMinutes(1);
        }
        BigDecimal amount = sumOfHourlyPrices.divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
        return new Result(amount, minute.toInstant());
    }

    /** Is parking charged at this moment? (Outside the charging hours parking is free and cannot be bought.) */
    public boolean isChargingTime(List<Tariff> tariffs, Instant time) {
        return tariffAt(tariffs, time.atZone(ZONE)) != null;
    }

    private static Tariff tariffAt(List<Tariff> tariffs, ZonedDateTime minute) {
        for (Tariff tariff : tariffs) {
            if (applies(tariff, minute)) {
                return tariff;
            }
        }
        return null;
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
