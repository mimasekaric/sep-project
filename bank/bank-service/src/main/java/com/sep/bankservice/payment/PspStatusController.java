package com.sep.bankservice.payment;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /api/psp/payments?merchantId=...&stan=... (payment-contracts.md, section 3.3).
 * Under /api/psp/**, so only a PSP plug-in certificate gets here (SecurityConfig, mTLS).
 * pspTimestamp from the contract may be sent, but MERCHANT_ID + STAN already identify the payment.
 */
@RestController
public class PspStatusController {

    private final PspStatusService pspStatusService;

    public PspStatusController(PspStatusService pspStatusService) {
        this.pspStatusService = pspStatusService;
    }

    @GetMapping("/api/psp/payments")
    public PspResultNotice status(@RequestParam String merchantId, @RequestParam Long stan) {
        return pspStatusService.status(merchantId, stan);
    }
}
