package com.sep.bankservice.payment;

import java.util.UUID;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/**
 * Called by bank-frontend (the payment form). No login: the random PAYMENT_ID gives access.
 */
@RestController
@RequestMapping("/api/payment")
public class PaymentFormController {

    private final PaymentFormService paymentFormService;
    private final CardPaymentService cardPaymentService;
    private final PspNotifier pspNotifier;

    public PaymentFormController(PaymentFormService paymentFormService, CardPaymentService cardPaymentService,
                                 PspNotifier pspNotifier) {
        this.paymentFormService = paymentFormService;
        this.cardPaymentService = cardPaymentService;
        this.pspNotifier = pspNotifier;
    }

    @GetMapping("/{paymentId}")
    public PaymentFormResponse getForm(@PathVariable UUID paymentId) {
        return paymentFormService.getForm(paymentId);
    }
    /** The buyer pays with a card (spec steps 4-5); then the PSP is told the result (step 6). */
    @PostMapping("/{paymentId}")
    public PaymentResultResponse pay(@PathVariable UUID paymentId, @Valid @RequestBody CardPaymentRequest card) {
        PaymentResultResponse result = cardPaymentService.pay(paymentId, card);
        // pay() is @Transactional and has returned: the payment is committed before the PSP hears about it
        pspNotifier.notifyResult(paymentId);
        return result;
    }
}
