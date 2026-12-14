package com.sep.transactionservice.merchant;

import java.util.List;
import java.util.Optional;


public record MerchantInfo(
    String merchantId,
    String merchantName,
    Long clientId,
    List<PaymentMethodInfo> paymentMethods,
    String successUrl,
    String failedUrl,
    String errorUrl
) {

    public List<String> paymentMethodCodes() {
        return paymentMethods.stream().map(PaymentMethodInfo::code).toList();
    }


    public Optional<PaymentMethodInfo> findPaymentMethod(String code) {
        return paymentMethods.stream().filter(m -> m.code().equals(code)).findFirst();
    }

}

