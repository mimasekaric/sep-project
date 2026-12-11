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
        PriceCalculator.Result result = calculator.calculate(weekdays, at("2026-12-07T10:32"), 60);
        assertThat(result.amount()).isEqualByComparingTo("150.00");
        assertThat(result.endTime()).isEqualTo(at("2026-12-07T11:32"));
    }

    @Test
    void twoHoursCostTwiceTheHourlyPrice() {
        PriceCalculator.Result result = calculator.calculate(weekdays, at("2026-12-07T10:00"), 120);
        assertThat(result.amount()).isEqualByComparingTo("300.00");
        assertThat(result.endTime()).isEqualTo(at("2026-12-07T12:00"));
    }

    @Test
    void remainingTimeContinuesOnTheNextChargingDay() {
        // Monday 20:32: 28 min today, the other 32 min on Tuesday from 07:00. Full hour is paid.
        PriceCalculator.Result result = calculator.calculate(weekdays, at("2026-12-07T20:32"), 60);
        assertThat(result.amount()).isEqualByComparingTo("150.00");
        assertThat(result.endTime()).isEqualTo(at("2026-12-08T07:32"));
    }

    @Test
    void remainingTimeSkipsTheWeekend() {
        // Friday 20:30: 30 min today, the other 30 min on Monday from 07:00
        PriceCalculator.Result result = calculator.calculate(weekdays, at("2026-12-11T20:30"), 60);
        assertThat(result.endTime()).isEqualTo(at("2026-12-14T07:30"));
    }

    @Test
    void differentPricesOnDifferentDays() {
        List<Tariff> tariffs = List.of(
                tariff("MON-FRI", "07:00", "21:00", "150.00"),
                tariff("SAT", "07:00", "14:00", "100.00"));
        // Saturday 13:00 for 2 hours: 1 h on Saturday at 100, Sunday is free, 1 h on Monday at 150
        PriceCalculator.Result result = calculator.calculate(tariffs, at("2026-12-12T13:00"), 120);
        assertThat(result.amount()).isEqualByComparingTo("250.00");
        assertThat(result.endTime()).isEqualTo(at("2026-12-14T08:00"));
    }

    @Test
    void chargingTime() {
        assertThat(calculator.isChargingTime(weekdays, at("2026-12-07T10:00"))).isTrue();
        assertThat(calculator.isChargingTime(weekdays, at("2026-12-07T21:00"))).isFalse(); // ends at 21:00
        assertThat(calculator.isChargingTime(weekdays, at("2026-12-13T10:00"))).isFalse(); // Sunday
    }

    @Test
    void dayRanges() {
        assertThat(PriceCalculator.dayMatches("MON-FRI", DayOfWeek.WEDNESDAY)).isTrue();
        assertThat(PriceCalculator.dayMatches("MON-FRI", DayOfWeek.SATURDAY)).isFalse();
        assertThat(PriceCalculator.dayMatches("SAT", DayOfWeek.SATURDAY)).isTrue();
        assertThat(PriceCalculator.dayMatches("MON-SUN", DayOfWeek.SUNDAY)).isTrue();
    }
}
