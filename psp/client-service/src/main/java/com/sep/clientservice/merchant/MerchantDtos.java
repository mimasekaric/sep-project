package com.sep.clientservice.merchant;

import java.util.List;

/** Views of merchants and their payment methods, shared by the admin and the client portal. */
public final class MerchantDtos {

    private MerchantDtos() {
    }

    /**
     * One payment method of the PSP from the point of view of a merchant.
     *
     * @param subscribed the merchant has chosen this method at least once
     * @param config     method settings; only in admin views (null in the client portal)
     */
    public record MethodState(String code, boolean subscribed, boolean active, String config) {
    }

    public record MerchantView(String merchantId, String name, List<MethodState> paymentMethods) {
    }
}
