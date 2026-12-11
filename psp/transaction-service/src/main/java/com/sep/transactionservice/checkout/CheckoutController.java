package com.sep.transactionservice.checkout;

import java.util.UUID;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/**
 * Called by the PSP checkout page (psp-checkout) through psp-gateway. No API key: the buyer has none,
 * the random transaction UUID is what gives access.
 */
@RestController
@RequestMapping("/api/checkout")
public class CheckoutController {

    private final CheckoutService checkoutService;

    public CheckoutController(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @GetMapping("/{transactionId}")
    public CheckoutResponse getCheckout(@PathVariable UUID transactionId) {
        return checkoutService.getCheckout(transactionId);
    }
    @PostMapping("/{transactionId}/method")
    public ChooseMethodResponse chooseMethod(@PathVariable UUID transactionId,
                                             @Valid @RequestBody ChooseMethodRequest request) {
        return checkoutService.chooseMethod(transactionId, request.method());
    }
    /** Called by the result page (psp-checkout) after the bank. */
    @GetMapping("/result/{paymentId}")
    public CheckoutResultResponse getResult(@PathVariable String paymentId) {
        return checkoutService.getResult(paymentId);
    }
}
