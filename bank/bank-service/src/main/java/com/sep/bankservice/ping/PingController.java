package com.sep.bankservice.ping;

import java.security.Principal;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Phase 0 connectivity checks. Remove once the bank has real endpoints.
 */
@RestController
public class PingController {

    /** Public TLS check (used by bank-frontend through nginx). */
    @GetMapping("/api/payment/ping")
    public Map<String, String> publicPing() {
        return Map.of("service", "bank-service", "status", "ok");
    }

    /** mTLS check: reachable only with a PSP plug-in client certificate. */
    @GetMapping("/api/psp/ping")
    public Map<String, String> pspPing(Principal principal) {
        return Map.of("service", "bank-service", "status", "ok", "client", principal.getName());
    }
}
