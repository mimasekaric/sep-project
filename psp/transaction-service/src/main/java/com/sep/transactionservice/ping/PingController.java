package com.sep.transactionservice.ping;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Phase 0 connectivity check (gateway routing + TLS). Remove once the service has real endpoints.
 */
@RestController
public class PingController {

    @GetMapping("/api/payments/ping")
    public Map<String, String> ping() {
        return Map.of("service", "transaction-service", "status", "ok");
    }
}
