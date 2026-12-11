package com.sep.bankservice.exchangerate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class ExchangeRateServiceTest {

    private final ExchangeRateRepository repository = mock(ExchangeRateRepository.class);
    private final ExchangeRateService service = new ExchangeRateService(repository);

    @Test
    void rsdStaysTheSame() {
        assertThat(service.toRsd(new BigDecimal("250"), "RSD")).isEqualByComparingTo("250.00");
    }

    @Test
    void eurIsConvertedWithTheBanksRate() {
        ExchangeRate rate = new ExchangeRate();
        rate.setRate(new BigDecimal("117.200000"));
        when(repository.findFirstByIdCurrencyAndIdRateDateLessThanEqualOrderByIdRateDateDesc(eq("EUR"),
                any(LocalDate.class))).thenReturn(Optional.of(rate));
        // 3.00 EUR x 117.2 = 351.60 RSD
        assertThat(service.toRsd(new BigDecimal("3.00"), "EUR")).isEqualByComparingTo("351.60");
    }

    @Test
    void unknownCurrency() {
        when(repository.findFirstByIdCurrencyAndIdRateDateLessThanEqualOrderByIdRateDateDesc(eq("JPY"),
                any(LocalDate.class))).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.toRsd(BigDecimal.ONE, "JPY")).isInstanceOf(IllegalArgumentException.class);
    }
}
