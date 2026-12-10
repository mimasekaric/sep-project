package com.sep.transactionservice.checkout;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ChooseMethodRequest(
    @NotBlank @Pattern(regexp = "[A-Z_]{2,30}")
    String method
) {
}
