package com.sep.parkingservice.order;

import java.math.BigDecimal;
import java.util.UUID;

/** Answer to "start parking": the frontend redirects the buyer to paymentUrl (PSP checkout). */
public record OrderCreatedResponse(UUID merchantOrderId, BigDecimal amount, String currency, String paymentUrl) {
}
