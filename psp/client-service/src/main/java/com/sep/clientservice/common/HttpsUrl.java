package com.sep.clientservice.common;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** A required https:// URL of at most 500 characters (PCI DSS 4: the PSP talks to clients only over TLS). */
@Documented
@Constraint(validatedBy = {})
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@NotBlank
@Size(max = 500)
@Pattern(regexp = "^https://[^\\s/?#]+[^\\s]*$", message = "must be an https:// URL")
public @interface HttpsUrl {
    String message() default "must be an https:// URL";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
