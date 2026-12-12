package com.sep.bankservice.qr;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import com.sep.bankservice.payment.PaymentStatus;

/**
 * What the bank's QR page shows (bank-frontend /qr/{paymentId}).
 *
 * @param qrText    NBS IPS QR text the page turns into a QR image; the buyer scans it with the mobile bank app
 * @param amount    original amount and currency of the order (e.g. 3.00 EUR)
 * @param amountRsd what the buyer pays, converted with the bank's rate (IPS works only in RSD)
 * @param returnUrl PSP result page, set only when the payment is finished (the page then sends the buyer there)
 */
public record QrPageResponse(
    UUID paymentId,
    PaymentStatus status,
    String qrText,
    String payeeName,
    String payeeAccount,
    BigDecimal amountRsd,
    BigDecimal amount,
    String currency,
    Instant expiresAt,
    String returnUrl
) {
}
