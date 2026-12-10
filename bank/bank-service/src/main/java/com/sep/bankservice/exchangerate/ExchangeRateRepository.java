package com.sep.bankservice.exchangerate;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ExchangeRateRepository extends JpaRepository<ExchangeRate, ExchangeRateId> {
    /** The newest rate of a currency (the seed inserts the rates of the day the database was created). */
    Optional<ExchangeRate> findFirstByIdCurrencyOrderByIdRateDateDesc(String currency);
}

