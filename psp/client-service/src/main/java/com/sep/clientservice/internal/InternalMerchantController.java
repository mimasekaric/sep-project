package com.sep.clientservice.internal;

import java.security.Principal;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sep.clientservice.internal.InternalDtos.AuthenticateMerchantRequest;
import com.sep.clientservice.internal.InternalDtos.AuthenticatedMerchant;
import com.sep.clientservice.internal.InternalDtos.MerchantDetails;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Internal API for other PSP services. Not routed by psp-gateway; callers authenticate with their client
 * certificate (mTLS), see SecurityConfig. Call it with the auto-configured {@code RestClient.Builder}
 * ({@code @LoadBalanced}, {@code https://client-service/internal/...}): it presents the service's certificate.
 */
@RestController
@RequestMapping("/internal/merchants")
@RequiredArgsConstructor
public class InternalMerchantController {

    private final InternalMerchantService service;

    /** transaction-service: validates MERCHANT_ID + API key of a transaction init request. 401 if invalid. */
    @PostMapping("/authenticate")
    public AuthenticatedMerchant authenticate(Principal caller, @Valid @RequestBody AuthenticateMerchantRequest request) {
        return service.authenticate(request, caller.getName());
    }

    /**
     * URLs, webhook secret and active methods with their settings. 404 if the merchant does not exist.
     * The webhook (HMAC) secret is included only for notification-service, the service that signs the webhooks.
     */
    @GetMapping("/{merchantId}")
    public MerchantDetails details(Principal caller, @PathVariable String merchantId) {
        return service.details(merchantId, caller.getName());
    }
}
