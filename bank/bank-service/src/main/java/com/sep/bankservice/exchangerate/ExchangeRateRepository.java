package com.sep.bankservice.exchangerate;

import java.time.LocalDate;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ExchangeRateRepository extends JpaRepository<ExchangeRate, ExchangeRateId> {

    /** Newest rate of the currency on or before the given day (id.currency, id.rateDate). */
    Optional<ExchangeRate> findFirstByIdCurrencyAndIdRateDateLessThanEqualOrderByIdRateDateDesc(String currency,
                                                                                              LocalDate date);
}
