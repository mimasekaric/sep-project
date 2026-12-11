package com.sep.bankservice.qr;

import java.math.BigDecimal;

/**
 * What goes into an NBS IPS QR code (tags R, N, I, SF, S, RO). The other tags (K, V, C) are always the same.
 *
 * @param account     payee's account, 18 digits without dashes (tag R)
 * @param payeeName   payee's name, max 70 characters (tag N)
 * @param amountRsd   amount in RSD (tag I) - IPS works only in dinars, so other currencies are converted first
 * @param paymentCode 3-digit payment code (tag SF), e.g. 221 = trade in goods and services, final consumption
 * @param purpose     payment purpose, max 35 characters, optional (tag S)
 * @param reference   model + reference number, max 25 characters, optional (tag RO), e.g. "00" + payment id
 */
public record IpsQrData(String account, String payeeName, BigDecimal amountRsd, String paymentCode,
                        String purpose, String reference) {
}
