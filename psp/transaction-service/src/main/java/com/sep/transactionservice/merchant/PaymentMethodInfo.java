package com.sep.transactionservice.merchant;

import java.util.Map;


public record PaymentMethodInfo(String code, Map<String, String> config) {
}
