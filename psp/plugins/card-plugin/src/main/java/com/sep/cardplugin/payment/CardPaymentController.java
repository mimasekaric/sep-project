package com.sep.cardplugin.payment;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/**
 * Plug-in endpoint called by transaction-service (same path for every plug-in: /api/plugin/payments).
 * Translates format D into the bank's Table 2. The plug-in never sees card data: the buyer enters it at the bank.
 */
@RestController
public class CardPaymentController {

    static final String METHOD = "CARD";

    private final BankClient bankClient;

    public CardPaymentController(BankClient bankClient) {
        this.bankClient = bankClient;
    }

    @PostMapping("/api/plugin/payments")
    public PluginPaymentResponse startPayment(@Valid @RequestBody PluginPaymentRequest request) {
        String bankMerchantId = request.config().get("bankMerchantId");
        if (bankMerchantId == null || bankMerchantId.isBlank()) {
            throw new IllegalArgumentException("Merchant has no bankMerchantId for CARD");
        }
        BankPaymentResponse bank = bankClient.createPayment(new BankPaymentRequest(
            bankMerchantId, request.amount(), request.currency(),
            request.stan(), request.pspTimestamp(), METHOD));
        return new PluginPaymentResponse(bank.paymentId(), bank.paymentUrl());
    }

    @ExceptionHandler(BankUnavailableException.class)
    public ResponseEntity<String> bankUnavailable(BankUnavailableException e) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(e.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> badRequest(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(e.getMessage());
    }
}
