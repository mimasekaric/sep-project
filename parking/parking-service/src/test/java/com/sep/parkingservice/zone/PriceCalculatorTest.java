package com.sep.parkingservice.zone;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;

class PriceCalculatorTest {

    private final PriceCalculator calculator = new PriceCalculator();

    private static Tariff tariff(String days, String from, String to, String pricePerHour) {
        Tariff tariff = new Tariff();
        tariff.setDays(days);
        tariff.setTimeFrom(LocalTime.parse(from));
        tariff.setTimeTo(LocalTime.parse(to));
        tariff.setPricePerHour(new BigDecimal(pricePerHour));
        return tariff;
    }

    /** Local time in Belgrade. 2026-12-07 is a Monday, 2026-12-13 a Sunday. */
    private static Instant at(String localDateTime) {
        return LocalDateTime.parse(localDateTime).atZone(PriceCalculator.ZONE).toInstant();
    }

    private final List<Tariff> weekdays = List.of(tariff("MON-FRI", "07:00", "21:00", "150.00"));

    @Test
    void oneHourInsideChargingHours() {
        assertThat(calculator.calculate(weekdays, at("2026-12-07T10:00"), 60)).isEqualByComparingTo("150.00");
    }

    @Test
    void ninetyMinutes() {
        assertThat(calculator.calculate(weekdays, at("2026-12-07T10:00"), 90)).isEqualByComparingTo("225.00");
    }

    @Test
    void onlyTheMinutesBeforeTheEndOfChargingHoursArePaid() {
        // 20:30 - 21:30, charging ends at 21:00 → half an hour
        assertThat(calculator.calculate(weekdays, at("2026-12-07T20:30"), 60)).isEqualByComparingTo("75.00");
    }

    @Test
    void freeOnADayWithoutTariff() {
        assertThat(calculator.calculate(weekdays, at("2026-12-13T10:00"), 60)).isEqualByComparingTo("0.00");
    }

    @Test
    void differentPricesOnDifferentDays() {
        List<Tariff> tariffs = List.of(
                tariff("MON-FRI", "07:00", "21:00", "150.00"),
                tariff("SAT", "07:00", "14:00", "100.00"));
        // Saturday 2026-12-12 at 13:00 for 2 hours: 1 h at 100, then free after 14:00
        assertThat(calculator.calculate(tariffs, at("2026-12-12T13:00"), 120)).isEqualByComparingTo("100.00");
    }

    @Test
    void dayRanges() {
        assertThat(PriceCalculator.dayMatches("MON-FRI", DayOfWeek.WEDNESDAY)).isTrue();
        assertThat(PriceCalculator.dayMatches("MON-FRI", DayOfWeek.SATURDAY)).isFalse();
        assertThat(PriceCalculator.dayMatches("SAT", DayOfWeek.SATURDAY)).isTrue();
        assertThat(PriceCalculator.dayMatches("MON-SUN", DayOfWeek.SUNDAY)).isTrue();
    }
}
