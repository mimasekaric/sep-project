package com.sep.cardplugin.payment;

import java.security.Principal;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

/**
 * The bank reports the final status of a card payment (spec step 6, sequence 1 step 10).
 * Only the bank's certificate is accepted here (SecurityConfig).
 */
@RestController
public class BankCallbackController {

    private static final Logger log = LoggerFactory.getLogger(BankCallbackController.class);

    private final TransactionServiceClient transactionServiceClient;

    public BankCallbackController(TransactionServiceClient transactionServiceClient) {
        this.transactionServiceClient = transactionServiceClient;
    }

    @PostMapping("/api/card/callback")
    public Map<String, String> bankResult(@Valid @RequestBody BankResult result, Principal caller) {
        log.info("Result from {} for STAN {}: {}", caller.getName(), result.stan(), result.status());
        String pspStatus = transactionServiceClient.forwardBankResult(result);
        return Map.of("status", pspStatus == null ? "UNKNOWN" : pspStatus);
    }

    @ExceptionHandler(BankUnavailableException.class)
    public ResponseEntity<String> pspUnavailable(BankUnavailableException e) {
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(e.getMessage());
    }
}
