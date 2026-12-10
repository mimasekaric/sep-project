package com.sep.transactionservice.payment;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/**
 * Transaction initialization called by a merchant (e.g. the parking system) through psp-gateway.
 */
@RestController
@RequestMapping("/api/payments")
public class PaymentInitController {

    private final PaymentInitService paymentInitService;

    public PaymentInitController(PaymentInitService paymentInitService) {
        this.paymentInitService = paymentInitService;
    }

    /**
     * 201 Created for a new transaction, 200 OK when the same merchantOrderId was already initialized.
     */
    @PostMapping("/init")
    public ResponseEntity<InitPaymentResponse> init(
        @RequestHeader(name = "X-API-Key", required = false) String apiKey,
        @Valid @RequestBody InitPaymentRequest request) {
        InitPaymentResult result = paymentInitService.init(request, apiKey);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.response());
    }
}
