package com.sep.parkingservice.order;

/**
 * Payment status of a parking order. Extend as needed.
 */
public enum OrderStatus {
    PENDING, PAID, FAILED, CANCELLED, ERROR, REFUNDED
}
