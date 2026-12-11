package com.sep.transactionservice.error;

import java.time.Instant;

/**
 * The same error format for every endpoint (format J).
 */
public record ErrorResponse(String code, String message, Instant timestamp) {

    public static ErrorResponse of(String code, String message) {
        return new ErrorResponse(code, message, Instant.now());
    }
}
