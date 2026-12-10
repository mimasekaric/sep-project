package com.sep.bankservice.payment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Card data from the payment form (spec step 4): PAN, SECURITY_CODE, CARD_HOLDER_NAME, MM/YY.
 * Never stored, never logged, and toString() is overridden so it cannot leak by accident.
 */
public record CardPaymentRequest(
    @NotBlank @Pattern(regexp = "\\d{13,19}") String pan,
    @NotBlank @Pattern(regexp = "\\d{3}") String securityCode,
    @NotBlank @Size(max = 100) String cardHolderName,
    @NotBlank @Pattern(regexp = "(0[1-9]|1[0-2])/\\d{2}") String expiry
) {
    @Override
    public String toString() {
        return "CardPaymentRequest[card data hidden]";
    }
}
