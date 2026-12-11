package com.sep.bankservice.qr;

import java.math.RoundingMode;
import java.util.List;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Builds the text of an NBS IPS QR code (the QR image is drawn from this text on the bank's payment page).
 * <p>
 * Format from the NBS guidelines (ips.nbs.rs): fields are "TAG:value" pairs separated by "|", in this order:
 * K, V, C, R, N, I, P, SF, S, RO. Optional tags without a value are left out, and there is no "|" at the end.
 * Example: {@code K:PR|V:01|C:1|R:265000100000000681|N:Online Parking d.o.o.|I:RSD351,60|SF:221|S:Parking|RO:00123}
 */
@Component
@RequiredArgsConstructor
public class IpsQrGenerator {

    private final IpsQrValidator validator;

    public String generate(IpsQrData data) {
        StringBuilder text = new StringBuilder();
        text.append("K:PR");      // identification code: payee's QR code
        text.append("|V:01");     // version
        text.append("|C:1");      // character set: UTF-8
        text.append("|R:").append(data.account());
        text.append("|N:").append(data.payeeName());
        text.append("|I:").append(amount(data));
        text.append("|SF:").append(data.paymentCode());
        if (hasText(data.purpose())) {
            text.append("|S:").append(data.purpose());
        }
        if (hasText(data.reference())) {
            text.append("|RO:").append(data.reference());
        }

        // never hand out a code that a bank app would refuse
        List<String> errors = validator.validate(text.toString());
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException("Invalid IPS QR data: " + String.join("; ", errors));
        }
        return text.toString();
    }

    /** "RSD" + amount with a decimal comma, e.g. 3596.13 → "RSD3596,13". */
    private static String amount(IpsQrData data) {
        return "RSD" + data.amountRsd().setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
