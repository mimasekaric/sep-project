package com.sep.parkingservice.order;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record OrderResponse(Long id, UUID merchantOrderId, String zoneName, String licensePlate, OrderType type,
                            int durationMinutes, BigDecimal amount, String currency, OrderStatus status,
                            String globalTransactionId, Instant createdAt) {

    public static OrderResponse from(ParkingOrder order) {
        return new OrderResponse(order.getId(), order.getMerchantOrderId(), order.getZone().getName(),
                order.getVehicle().getLicensePlate(), order.getType(), order.getDurationMinutes(), order.getAmount(),
                order.getCurrency(), order.getStatus(), order.getGlobalTransactionId(), order.getCreatedAt());
    }
}
