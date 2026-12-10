package com.sep.bankservice.error;

import java.time.Instant;

/**
 * The same error format as the PSP (format J).
 */
public record ErrorResponse(String code, String message, Instant timestamp) {

    public static ErrorResponse of(String code, String message) {
        return new ErrorResponse(code, message, Instant.now());
    }
}
