package com.sep.transactionservice.result;

import java.util.Map;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/**
 * Internal endpoint for payment plug-ins (card-plugin forwards the bank's result here).
 * Not routed by psp-gateway (only /api/payments/** and /api/checkout/** are), so it is not reachable
 * from outside the PSP network. Restricting it to plug-in certificates comes with the PCI DSS phase.
 */
@RestController
public class BankResultController {

    private final PaymentResultService paymentResultService;

    public BankResultController(PaymentResultService paymentResultService) {
        this.paymentResultService = paymentResultService;
    }

    @PostMapping("/internal/payments/bank-result")
    public Map<String, String> bankResult(@Valid @RequestBody BankResult result) {
        return Map.of("status", paymentResultService.applyBankResult(result).name());
    }
}
