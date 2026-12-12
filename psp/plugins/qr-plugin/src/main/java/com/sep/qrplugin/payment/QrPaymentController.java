package com.sep.qrplugin.payment;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/**
 * Plug-in endpoint called by transaction-service (same path for every plug-in: /api/plugin/payments).
 * Same request to the bank as the card plug-in, only with method QR (sequence 2, step 6). The bank answers with
 * the address of its page with the QR code, where transaction-service sends the buyer.
 */
@RestController
public class QrPaymentController {

    static final String METHOD = "QR";

    private final BankClient bankClient;
    private final OpenQrPayments openPayments;

    public QrPaymentController(BankClient bankClient, OpenQrPayments openPayments) {
        this.bankClient = bankClient;
        this.openPayments = openPayments;
    }

    @PostMapping("/api/plugin/payments")
    public PluginPaymentResponse startPayment(@Valid @RequestBody PluginPaymentRequest request) {
        String bankMerchantId = request.config().get("bankMerchantId");
        if (bankMerchantId == null || bankMerchantId.isBlank()) {
            throw new IllegalArgumentException("Merchant has no bankMerchantId for QR");
        }
        BankPaymentResponse bank = bankClient.createPayment(new BankPaymentRequest(
            bankMerchantId, request.amount(), request.currency(),
            request.stan(), request.pspTimestamp(), METHOD));

        // from now on QrStatusChecker asks the bank until the payment is finished
        openPayments.add(new OpenQrPayments.OpenPayment(bankMerchantId, request.stan(), bank.expiresAt()));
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
