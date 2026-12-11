package com.sep.bankservice.exchangerate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Converts an amount to dinars with the bank's exchange rate (spec: IPS QR payments are in RSD only, so a payment
 * in another currency is converted with the bank's rate). The rate of today is used, or the latest one before today
 * (e.g. no new rate list over the weekend).
 */
@Service
@RequiredArgsConstructor
public class ExchangeRateService {

    private final ExchangeRateRepository rates;

    public BigDecimal toRsd(BigDecimal amount, String currency) {
        if ("RSD".equals(currency)) {
            return amount.setScale(2, RoundingMode.HALF_UP);
        }
        LocalDate today = LocalDate.now(ZoneId.of("Europe/Belgrade"));
        ExchangeRate rate = rates.findFirstByIdCurrencyAndIdRateDateLessThanEqualOrderByIdRateDateDesc(currency, today)
                .orElseThrow(() -> new IllegalArgumentException("The bank has no exchange rate for " + currency));
        return amount.multiply(rate.getRate()).setScale(2, RoundingMode.HALF_UP);
    }
}
