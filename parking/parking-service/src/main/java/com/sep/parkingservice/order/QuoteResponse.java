package com.sep.parkingservice.order;

import java.math.BigDecimal;
import java.time.Instant;

public record QuoteResponse(BigDecimal amount, String currency, Instant startTime, Instant endTime) {
}
