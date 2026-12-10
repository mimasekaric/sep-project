package com.sep.clientservice.common;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Generation and hashing of credentials (API keys, webhook secrets, temporary passwords, MERCHANT_ID).
 * Everything random comes from {@link SecureRandom}.
 */
public final class Secrets {

    private static final SecureRandom RANDOM = new SecureRandom();
    /** No look-alike characters (0/O, 1/l/I), so a temporary password can be typed without mistakes. */
    private static final String PASSWORD_LETTERS = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String PASSWORD_DIGITS = "23456789";
    private static final String MERCHANT_ID_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private Secrets() {
    }

    /** {@code bytes} random bytes, base64url without padding. */
    public static String randomToken(int bytes) {
        byte[] buffer = new byte[bytes];
        RANDOM.nextBytes(buffer);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buffer);
    }

    /** API key of a client (256 bits). Only its SHA-256 hash is stored. */
    public static String newApiKey() {
        return "psp_" + randomToken(32);
    }

    /** Secret used to sign the status webhooks of a client (HMAC). */
    public static String newHmacSecret() {
        return randomToken(32);
    }

    /** MERCHANT_ID given to a merchant by the PSP (spec Table 1), e.g. MER-7KX2Q9HD. */
    public static String newMerchantId() {
        return "MER-" + random(MERCHANT_ID_CHARS, 8);
    }

    /** 16 characters with at least one letter and one digit - satisfies {@code PasswordPolicy}. */
    public static String newTemporaryPassword() {
        StringBuilder password = new StringBuilder(random(PASSWORD_LETTERS + PASSWORD_DIGITS, 14));
        password.insert(RANDOM.nextInt(password.length() + 1), random(PASSWORD_DIGITS, 1));
        password.insert(RANDOM.nextInt(password.length() + 1), random(PASSWORD_LETTERS, 1));
        return password.toString();
    }

    /**
     * SHA-256 (hex) of an API key. A plain hash is enough here: the key is 256 random bits, so it cannot be
     * guessed, and a fast hash keeps the check cheap for every payment request (unlike BCrypt).
     */
    public static String sha256Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Constant-time comparison of a raw API key with a stored hash. */
    public static boolean matchesSha256(String raw, String expectedHex) {
        if (raw == null || expectedHex == null) {
            return false;
        }
        return MessageDigest.isEqual(
                sha256Hex(raw).getBytes(StandardCharsets.US_ASCII),
                expectedHex.getBytes(StandardCharsets.US_ASCII));
    }

    private static String random(String alphabet, int length) {
        StringBuilder result = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            result.append(alphabet.charAt(RANDOM.nextInt(alphabet.length())));
        }
        return result.toString();
    }
}
