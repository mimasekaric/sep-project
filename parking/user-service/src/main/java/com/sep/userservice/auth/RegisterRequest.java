package com.sep.userservice.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Password rule from PCI DSS 8.3.6: at least 12 characters, with letters and digits.
 */
public record RegisterRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 12, max = 72, message = "must be at least 12 characters long")
        @Pattern(regexp = ".*[a-zA-Z].*", message = "must contain a letter")
        @Pattern(regexp = ".*[0-9].*", message = "must contain a digit")
        String password,
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName) {
}
