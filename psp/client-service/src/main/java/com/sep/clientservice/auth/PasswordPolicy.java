package com.sep.clientservice.auth;

import com.sep.clientservice.common.ApiException;

/**
 * Password rules of the PSP Dashboard (PCI DSS 8.3.6): at least 12 characters, letters and digits,
 * not the username. That the new password differs from the current one is checked by {@link AuthService}.
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 12;
    public static final int MAX_LENGTH = 128;

    private PasswordPolicy() {
    }

    public static void validate(String password, String username) {
        if (password == null || password.length() < MIN_LENGTH) {
            throw ApiException.badRequest("The password must have at least " + MIN_LENGTH + " characters");
        }
        if (password.length() > MAX_LENGTH) {
            throw ApiException.badRequest("The password must have at most " + MAX_LENGTH + " characters");
        }
        if (password.chars().noneMatch(Character::isLetter) || password.chars().noneMatch(Character::isDigit)) {
            throw ApiException.badRequest("The password must contain both letters and digits");
        }
        if (username != null && password.toLowerCase().contains(username.toLowerCase())) {
            throw ApiException.badRequest("The password must not contain the username");
        }
    }
}
