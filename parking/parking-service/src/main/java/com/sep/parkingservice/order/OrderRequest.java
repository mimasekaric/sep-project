package com.sep.parkingservice.order;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Start parking. There is no amount here on purpose: the server calculates the price itself.
 */
public record OrderRequest(@NotNull Long zoneId, @NotNull Long vehicleId, @Positive int durationMinutes) {
}
