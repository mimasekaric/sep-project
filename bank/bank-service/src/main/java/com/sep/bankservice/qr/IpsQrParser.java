package com.sep.bankservice.qr;

import java.util.HashMap;
import java.util.Map;

/**
 * Splits IPS QR text into its tags, e.g. "K:PR|V:01|...|RO:9790900001" -> {K=PR, V=01, ..., RO=9790900001}.
 * Check the text with IpsQrValidator first; this does not check anything.
 */
public final class IpsQrParser {

    private IpsQrParser() {
    }

    public static Map<String, String> parse(String text) {
        Map<String, String> tags = new HashMap<>();
        for (String field : text.split("\\|")) {
            int colon = field.indexOf(':');
            if (colon > 0) {
                tags.put(field.substring(0, colon), field.substring(colon + 1));
            }
        }
        return tags;
    }
}
