package com.sep.bankservice.exchangerate;

import java.math.BigDecimal;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * The bank's exchange rate for a currency on a day.
 */
@Entity
@Table(name = "exchange_rate")
@Getter
@Setter
@NoArgsConstructor
public class ExchangeRate {
    @EmbeddedId
    private ExchangeRateId id;

    /** RSD for 1 unit of the currency. */
    @Column(nullable = false, precision = 12, scale = 6)
    private BigDecimal rate;
}
