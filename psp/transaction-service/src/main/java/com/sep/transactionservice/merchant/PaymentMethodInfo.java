package com.sep.transactionservice.merchant;

import java.util.Map;

/**
 * An active payment method of a merchant and its settings (e.g. bankMerchantId for CARD and QR).
 */
public record PaymentMethodInfo(String code, Map<String, String> config) {
}
