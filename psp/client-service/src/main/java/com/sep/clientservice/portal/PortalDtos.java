package com.sep.clientservice.portal;

import java.util.List;

import com.sep.clientservice.common.HttpsUrl;
import com.sep.clientservice.merchant.MerchantDtos.MerchantView;

import jakarta.validation.constraints.NotNull;

/** Request and response bodies of the client portal ({@code /api/clients/me}). */
public final class PortalDtos {

    private PortalDtos() {
    }

    public record ClientOverview(
            Long id,
            String name,
            String webhookUrl,
            String successUrl,
            String failedUrl,
            String errorUrl,
            List<MerchantView> merchants) {
    }

    /** Spec Table 1, note b: the URLs are agreed with the PSP once, not sent with every payment. */
    public record UpdateUrlsRequest(
            @HttpsUrl String webhookUrl,
            @HttpsUrl String successUrl,
            @HttpsUrl String failedUrl,
            @HttpsUrl String errorUrl) {
    }

    public record SetMethodActiveRequest(@NotNull Boolean active) {
    }
}
