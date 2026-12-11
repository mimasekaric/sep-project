package com.sep.bankservice.exchangerate;

import java.time.LocalDate;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ExchangeRateRepository extends JpaRepository<ExchangeRate, ExchangeRateId> {

    /** Newest rate of the currency on or before the given day (id.currency, id.rateDate). */
    Optional<ExchangeRate> findFirstByIdCurrencyAndIdRateDateLessThanEqualOrderByIdRateDateDesc(String currency,
                                                                                              LocalDate date);
}

public interface ExchangeRateRepository extends JpaRepository<ExchangeRate, ExchangeRateId> {
    /** The newest rate of a currency (the seed inserts the rates of the day the database was created). */
    Optional<ExchangeRate> findFirstByIdCurrencyOrderByIdRateDateDesc(String currency);
}

