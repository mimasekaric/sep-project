package com.sep.bankservice.exchangerate;

import java.io.Serializable;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class ExchangeRateId implements Serializable {

    @Column(name = "currency", length = 3)
    private String currency;

    @Column(name = "rate_date")
    private LocalDate rateDate;
}
