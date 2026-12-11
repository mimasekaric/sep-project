package com.sep.userservice.user;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param minutesBeforeExpiry when the user is notified before the parking expires (spec: default 5 min)
 */
public record UpdateProfileRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @Min(1) @Max(120) int minutesBeforeExpiry) {
}
