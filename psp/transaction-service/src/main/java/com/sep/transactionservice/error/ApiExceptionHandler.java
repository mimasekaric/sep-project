package com.sep.transactionservice.error;

import java.util.stream.Collectors;

import com.sep.transactionservice.checkout.CheckoutException;
import com.sep.transactionservice.checkout.TransactionNotFoundException;
import com.sep.transactionservice.merchant.MerchantServiceUnavailableException;
import com.sep.transactionservice.plugin.PluginUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.sep.transactionservice.merchant.InvalidMerchantCredentialsException;
import com.sep.transactionservice.payment.NoActivePaymentMethodException;
import com.sep.transactionservice.payment.PaymentRequestConflictException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Turns exceptions into format J. Never returns stack traces or internal details to the caller.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    /** @Valid failed: lists the wrong fields, e.g. "amount: must be greater than 0". */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> validation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
            .map(f -> f.getField() + ": " + f.getDefaultMessage())
            .collect(Collectors.joining("; "));
        return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message);
    }

    /** Body is not valid JSON, or a value has the wrong type (e.g. a date that is not ISO 8601). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> unreadable(HttpMessageNotReadableException e) {
        return error(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", "Request body is not valid JSON or has wrong types");
    }

    @ExceptionHandler(InvalidMerchantCredentialsException.class)
    public ResponseEntity<ErrorResponse> credentials(InvalidMerchantCredentialsException e) {
        return error(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", e.getMessage());
    }

    @ExceptionHandler(NoActivePaymentMethodException.class)
    public ResponseEntity<ErrorResponse> noMethod(NoActivePaymentMethodException e) {
        return error(HttpStatus.BAD_REQUEST, "NO_ACTIVE_PAYMENT_METHOD", e.getMessage());
    }

    @ExceptionHandler(PaymentRequestConflictException.class)
    public ResponseEntity<ErrorResponse> conflict(PaymentRequestConflictException e) {
        return error(HttpStatus.CONFLICT, "ORDER_CONFLICT", e.getMessage());
    }
    @ExceptionHandler(TransactionNotFoundException.class)
    public ResponseEntity<ErrorResponse> notFound(TransactionNotFoundException e) {
        return error(HttpStatus.NOT_FOUND, "TRANSACTION_NOT_FOUND", e.getMessage());
    }

    /** A path value of the wrong type, e.g. /api/checkout/abc instead of a UUID. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> typeMismatch(MethodArgumentTypeMismatchException e) {
        return error(HttpStatus.BAD_REQUEST, "INVALID_PARAMETER", "Invalid value of " + e.getName());
    }

    /** Anything unexpected: full details only in our log, a generic message to the caller. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> unexpected(Exception e) {
        log.error("Unexpected error", e);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Unexpected error");
    }

    @ExceptionHandler(PluginUnavailableException.class)
    public ResponseEntity<ErrorResponse> pluginUnavailable(PluginUnavailableException e) {
        return error(HttpStatus.BAD_GATEWAY, "PAYMENT_METHOD_UNAVAILABLE", e.getMessage());
    }
    @ExceptionHandler(CheckoutException.class)
    public ResponseEntity<ErrorResponse> checkout(CheckoutException e) {
        return error(e.getStatus(), e.getCode(), e.getMessage());
    }

    private static ResponseEntity<ErrorResponse> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(ErrorResponse.of(code, message));
    }
    @ExceptionHandler(MerchantServiceUnavailableException.class)
    public ResponseEntity<ErrorResponse> merchantServiceUnavailable(MerchantServiceUnavailableException e) {
        return error(HttpStatus.BAD_GATEWAY, "MERCHANT_SERVICE_UNAVAILABLE", e.getMessage());
    }
}
