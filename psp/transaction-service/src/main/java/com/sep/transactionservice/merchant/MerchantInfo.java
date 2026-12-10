package com.sep.transactionservice.merchant;

import java.util.List;
import java.util.Optional;

/**
 * What the PSP knows about a merchant (format C): its active payment methods and the pre-agreed
 * redirect URLs (spec Table 1, note b).
 */
public record MerchantInfo(
    String merchantId,
    String merchantName,
    Long clientId,
    List<PaymentMethodInfo> paymentMethods,
    String successUrl,
    String failedUrl,
    String errorUrl
) {
    /** Codes of the active payment methods, e.g. ["CARD", "QR"]. */
    public List<String> paymentMethodCodes() {
        return paymentMethods.stream().map(PaymentMethodInfo::code).toList();
    }

    /** The active method with this code, if the merchant has it. */
    public Optional<PaymentMethodInfo> findPaymentMethod(String code) {
        return paymentMethods.stream().filter(m -> m.code().equals(code)).findFirst();
    }

}

