package com.sep.bankservice.payment;

import java.security.Principal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/**
 * Bank API for the PSP. Everything under /api/psp/** needs the client certificate of a PSP plug-in (mTLS),
 * checked by SecurityConfig before this code runs (spec step 3: the bank authenticates the PSP).
 */
@RestController
public class PspPaymentController {

    private static final Logger log = LoggerFactory.getLogger(PspPaymentController.class);

    private final PspPaymentService pspPaymentService;

    public PspPaymentController(PspPaymentService pspPaymentService) {
        this.pspPaymentService = pspPaymentService;
    }

    /** 201 Created for a new payment, 200 OK for a repeated MERCHANT_ID + STAN. */
    @PostMapping("/api/psp/payments")
    public ResponseEntity<PspPaymentResponse> createPayment(@Valid @RequestBody PspPaymentRequest request,
                                                            Principal psp) {
        log.info("Payment request from {} for merchant {} STAN {}", psp.getName(), request.merchantId(),
            request.stan());
        PspPaymentService.Result result = pspPaymentService.createPayment(request);
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.response());
    }
}
