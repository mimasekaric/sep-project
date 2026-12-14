package com.sep.bankservice.qr;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

/**
 * Checks that a text is a valid NBS IPS QR code (rules from the NBS guidelines on ips.nbs.rs).
 * The bank uses it before showing a QR code and when the mobile app sends back a scanned code.
 * Returns the list of errors; an empty list means the code is valid.
 */
@Component
public class IpsQrValidator {

    /** All tags in the only allowed order. */
    private static final List<String> TAG_ORDER = List.of("K", "V", "C", "R", "N", "I", "P", "SF", "S", "RO");
    private static final List<String> MANDATORY = List.of("K", "V", "C", "R", "N", "I", "SF");

    public List<String> validate(String text) {
        List<String> errors = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            errors.add("Text is empty");
            return errors;
        }
        if (text.startsWith("|") || text.endsWith("|")) {
            errors.add("Text cannot start or end with |");
            return errors;
        }

        List<String> found = new ArrayList<>();
        int lastPosition = -1;
        for (String field : text.split("\\|", -1)) {
            int colon = field.indexOf(':');
            if (colon < 1) {
                errors.add("Field '" + field + "' is not in the form TAG:value");
                continue;
            }
            String tag = field.substring(0, colon);
            String value = field.substring(colon + 1);
            int position = TAG_ORDER.indexOf(tag);
            if (position < 0) {
                errors.add("Unknown tag " + tag);
                continue;
            }
            // each tag at most once, and in the prescribed order
            if (position <= lastPosition) {
                errors.add("Tag " + tag + " is repeated or not in the right order");
            }
            lastPosition = position;
            found.add(tag);
            if (value.isEmpty()) {
                errors.add("Tag " + tag + " has no value (leave optional tags out instead)");
                continue;
            }
            checkValue(tag, value, errors);
        }

        for (String tag : MANDATORY) {
            if (!found.contains(tag)) {
                errors.add("Mandatory tag " + tag + " is missing");
            }
        }
        return errors;
    }

    private static void checkValue(String tag, String value, List<String> errors) {
        switch (tag) {
            case "K" -> {
                if (!value.equals("PR")) errors.add("K must be PR");
            }
            case "V" -> {
                if (!value.equals("01")) errors.add("V must be 01");
            }
            case "C" -> {
                if (!value.equals("1")) errors.add("C must be 1 (UTF-8)");
            }
            case "R" -> {
                if (!value.matches("\\d{18}")) {
                    errors.add("R must be the account number as 18 digits without dashes");
                } else if (!accountControlNumberOk(value)) {
                    errors.add("R has a wrong control number (last 2 digits)");
                }
            }
            case "N", "P" -> {
                if (value.length() > 70) errors.add(tag + " can have at most 70 characters");
                if (value.split("\n", -1).length > 3) errors.add(tag + " can have at most 3 lines");
            }
            case "I" -> {
                // "RSD", digits, a decimal comma and at most 2 decimals: RSD3596,13 / RSD1025,1 / RSD1025,
                if (!value.matches("RSD\\d+,\\d{0,2}") || value.length() < 5 || value.length() > 18) {
                    errors.add("I must look like RSD1025,50 (5 to 18 characters)");
                } else if (value.substring(3).replace(",", "").chars().allMatch(c -> c == '0')) {
                    errors.add("I must be more than 0");
                }
            }
            case "SF" -> {
                if (!value.matches("[12]\\d{2}")) errors.add("SF must be a 3-digit payment code starting with 1 or 2");
            }
            case "S" -> {
                if (value.length() > 35 || value.contains("\n")) errors.add("S can have at most 35 characters in one line");
            }
            case "RO" -> {
                if (value.length() > 25 || value.contains("\n") || value.contains(" ")) {
                    errors.add("RO can have at most 25 characters, without spaces or new lines");
                } else if (value.startsWith("97") && !model97Ok(value.substring(2))) {
                    errors.add("RO is not a valid reference number under model 97");
                }
            }
            default -> {
            }
        }
    }

    /**
     * Serbian account number: the last 2 digits are a control number of the first 16:
     * control = 98 - (first16 * 100 mod 97). E.g. 265-0001000000006-81.
     */
    static boolean accountControlNumberOk(String account) {
        return controlNumber(account.substring(0, 16)) == Integer.parseInt(account.substring(16));
    }

    /** Model 97: the first 2 digits are the control number of the rest, e.g. 97 14 123412. Digits only. */
    static boolean model97Ok(String reference) {
        if (!reference.matches("\\d{3,}")) {
            return false;
        }
        return controlNumber(reference.substring(2)) == Integer.parseInt(reference.substring(0, 2));
    }

    /** Builds a model 97 reference: control number + digits, e.g. "123412" -> "14123412" (RO is "97" + this). */
    static String model97Reference(String digits) {
        return String.format("%02d", controlNumber(digits)) + digits;
    }

    /** ISO 7064 MOD 97-10, used for both rules above. */
    private static int controlNumber(String digits) {
        int remainder = new BigInteger(digits).multiply(BigInteger.valueOf(100)).mod(BigInteger.valueOf(97)).intValue();
        return 98 - remainder;
    }
}
