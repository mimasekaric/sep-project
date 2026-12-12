package com.sep.clientservice.portal;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sep.clientservice.auth.TokenService;
import com.sep.clientservice.merchant.MerchantDtos.MerchantView;
import com.sep.clientservice.merchant.MerchantDtos.SetMethodConfigRequest;
import com.sep.clientservice.merchant.MerchantPaymentMethodService;
import com.sep.clientservice.portal.PortalDtos.ClientOverview;
import com.sep.clientservice.portal.PortalDtos.SetMethodActiveRequest;
import com.sep.clientservice.portal.PortalDtos.UpdateUrlsRequest;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * Client portal of the PSP Dashboard: overview and management of the chosen payment methods.
 * Only {@code ROLE_CLIENT} (see SecurityConfig); the client is always the one from the token, never from the URL.
 */
@RestController
@RequestMapping("/api/clients/me")
@RequiredArgsConstructor
public class ClientPortalController {

    private final ClientPortalService portal;
    private final MerchantPaymentMethodService merchantMethods;

    @GetMapping
    public ClientOverview overview(@AuthenticationPrincipal Jwt jwt) {
        return portal.overview(clientId(jwt));
    }

    @PutMapping("/urls")
    public ClientOverview updateUrls(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateUrlsRequest request) {
        return portal.updateUrls(clientId(jwt), request, jwt.getSubject());
    }

    /** Activate (also subscribe to a new method) or deactivate; at least one method must stay active. */
    @PutMapping("/merchants/{merchantId}/payment-methods/{code}")
    public MerchantView setMethodActive(@AuthenticationPrincipal Jwt jwt, @PathVariable String merchantId,
                                        @PathVariable String code, @Valid @RequestBody SetMethodActiveRequest request) {
        return merchantMethods.setActive(merchantId, clientId(jwt), code, request.active(), jwt.getSubject());
    }

    /** Settings of a subscribed method (bank MERCHANT_ID, PayPal account...); required ones cannot be left empty. */
    @PutMapping("/merchants/{merchantId}/payment-methods/{code}/config")
    public MerchantView setMethodConfig(@AuthenticationPrincipal Jwt jwt, @PathVariable String merchantId,
                                        @PathVariable String code, @Valid @RequestBody SetMethodConfigRequest request) {
        return merchantMethods.setConfig(merchantId, clientId(jwt), code, request.values(), jwt.getSubject());
    }

    private static Long clientId(Jwt jwt) {
        Number clientId = jwt.getClaim(TokenService.CLIENT_ID_CLAIM);
        return clientId.longValue();
    }
}
