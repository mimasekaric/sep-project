package com.sep.bankservice.qr;

import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Called by the QR page of bank-frontend. No login, like the card form: the random PAYMENT_ID gives access.
 * The page asks again every few seconds to see when the payment is done.
 */
@RestController
public class QrPageController {

    private final QrPaymentService qrPaymentService;

    public QrPageController(QrPaymentService qrPaymentService) {
        this.qrPaymentService = qrPaymentService;
    }

    @GetMapping("/api/payment/{paymentId}/qr")
    public QrPageResponse page(@PathVariable UUID paymentId) {
        return qrPaymentService.page(paymentId);
    }
}
