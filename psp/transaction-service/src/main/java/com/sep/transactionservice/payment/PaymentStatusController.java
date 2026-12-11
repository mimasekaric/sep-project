package com.sep.transactionservice.payment;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/payments/status (payment-contracts.md, section 5). Routed by psp-gateway like init.
 * 200 with the status, 404 if the merchant has no such transaction, 401 for a wrong API key.
 */
@RestController
public class PaymentStatusController {

    private final PaymentStatusService paymentStatusService;

    public PaymentStatusController(PaymentStatusService paymentStatusService) {
        this.paymentStatusService = paymentStatusService;
    }

    @GetMapping("/api/payments/status")
    public PaymentStatusResponse status(
        @RequestHeader(name = "X-API-Key", required = false) String apiKey,
        @RequestParam String merchantId,
        @RequestParam(required = false) String merchantOrderId,
        @RequestParam(required = false) String globalTransactionId) {
        return paymentStatusService.status(merchantId, apiKey, merchantOrderId, globalTransactionId);
    }
}
