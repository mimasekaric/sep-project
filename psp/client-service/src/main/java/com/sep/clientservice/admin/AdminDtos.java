package com.sep.clientservice.admin;

import java.time.Instant;
import java.util.List;

import com.sep.clientservice.common.HttpsUrl;
import com.sep.clientservice.merchant.MerchantDtos.MerchantView;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request and response bodies of {@code /api/admin} (super admin). */
public final class AdminDtos {

    private AdminDtos() {
    }

    /**
     * Registration of a new client with its first merchant and its administrator (spec: done by the super admin).
     *
     * @param merchantName name of the first merchant; the client name when empty
     */
    public record RegisterClientRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 100) String merchantName,
            @HttpsUrl String webhookUrl,
            @HttpsUrl String successUrl,
            @HttpsUrl String failedUrl,
            @HttpsUrl String errorUrl,
            @NotBlank @Pattern(regexp = "^[a-zA-Z0-9._-]{3,100}$",
                    message = "3-100 letters, digits, '.', '_' or '-'") String adminUsername,
            @NotEmpty List<@NotBlank String> paymentMethods) {
    }

    /**
     * Credentials shown ONCE. Only hashes (API key, password) are stored, so they cannot be shown again;
     * a lost API key or password is replaced with a new one.
     */
    public record RegisterClientResponse(
            Long clientId,
            String merchantId,
            String apiKey,
            String hmacSecret,
            String adminUsername,
            String temporaryPassword) {
    }

    public record ClientSummary(Long id, String name, List<String> merchantIds, List<String> usernames) {
    }

    public record ClientDetail(
            Long id,
            String name,
            String webhookUrl,
            String successUrl,
            String failedUrl,
            String errorUrl,
            List<MerchantView> merchants,
            List<UserView> users) {
    }

    public record UserView(Long id, String username, boolean mustChangePassword, boolean mfaEnabled,
                           boolean locked, Instant lockedUntil) {
    }

    public record AddMerchantRequest(
            @NotBlank @Size(max = 100) String name,
            @NotEmpty List<@NotBlank String> paymentMethods) {
    }

    public record SetMethodActiveRequest(@NotNull Boolean active) {
    }

    /** The new API key, shown once; the old one stops working immediately. */
    public record ApiKeyResponse(Long clientId, String apiKey) {
    }

    public record TemporaryPasswordResponse(String username, String temporaryPassword) {
    }

    /** A payment method with the settings every merchant fills in for it (e.g. the bank MERCHANT_ID). */
    public record PaymentMethodView(Long id, String code, List<FieldDefinition> fields) {
    }

    /**
     * One setting of a payment method.
     *
     * @param key    name the plug-in reads the value under (e.g. {@code bankMerchantId})
     * @param label  text shown next to the input in the Dashboard
     * @param secret the value is stored encrypted and never shown again (API keys, passwords)
     * @param locked  read by the plug-in code, cannot be removed
     */
    public record FieldDefinition(Long id, String key, String label, boolean required, boolean secret,
                                  boolean locked) {
    }

    /** @param required / secret false when left out */
    public record AddFieldRequest(
            @NotBlank @Pattern(regexp = "^[a-zA-Z][a-zA-Z0-9_]{0,49}$",
                    message = "1-50 letters, digits or '_', starting with a letter") String key,
            @NotBlank @Size(max = 100) String label,
            Boolean required,
            Boolean secret) {

        public boolean isRequired() {
            return Boolean.TRUE.equals(required);
        }

        public boolean isSecret() {
            return Boolean.TRUE.equals(secret);
        }
    }

    /** A new plug-in: its code must match the plug-in's {@code payment-method} Eureka metadata. */
    public record AddPaymentMethodRequest(
            @NotBlank @Pattern(regexp = "^[A-Z][A-Z0-9_]{1,29}$",
                    message = "2-30 capital letters, digits or '_'") String code) {
    }
}
