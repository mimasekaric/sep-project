package com.sep.userservice.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Password rules follow PCI DSS 8.3.6: at least 12 characters with letters and digits.
 * 72 is the BCrypt input limit.
 */
public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 12, max = 72, message = "must be 12 to 72 characters long")
        @Pattern(regexp = "^(?=.*\\p{L})(?=.*\\d).*$", message = "must contain at least one letter and one digit")
        String password,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName) {

    @Override
    public String toString() {
        return "RegisterRequest[email=" + email + "]"; // never print the password
    }
}
