package com.sep.clientservice.merchant;

import java.util.List;
import java.util.Map;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Views of merchants and their payment methods, shared by the admin and the client portal. */
public final class MerchantDtos {

    private MerchantDtos() {
    }

    /** Longest value of one setting. */
    public static final int MAX_VALUE_LENGTH = 500;

    /**
     * One setting of a payment method for a merchant.
     *
     * @param value    null for a secret field (never shown again) or when nothing is set
     * @param hasValue a value is set (also for a secret field)
     */
    public record FieldState(String key, String label, boolean required, boolean secret, String value,
                             boolean hasValue) {
    }

    /**
     * One payment method of the PSP from the point of view of a merchant.
     *
     * @param subscribed the merchant has chosen this method at least once
     * @param configured every required setting has a value (otherwise the plug-in cannot process payments)
     */
    public record MethodState(String code, boolean subscribed, boolean active, boolean configured,
                              List<FieldState> fields) {
    }

    public record MerchantView(String merchantId, String name, List<MethodState> paymentMethods) {
    }

    /**
     * New settings of a method, by field key. A missing or empty value removes the setting; for a secret field it
     * keeps the stored value (it is never sent to the browser, so the form cannot send it back).
     */
    public record SetMethodConfigRequest(@NotNull Map<String, @Size(max = MAX_VALUE_LENGTH) String> values) {
    }
}
