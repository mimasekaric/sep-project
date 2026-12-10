package com.sep.clientservice.auth;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import com.sep.clientservice.common.ApiException;
import com.sep.clientservice.common.Secrets;

class PasswordPolicyTest {

    @Test
    void acceptsLongPasswordWithLettersAndDigits() {
        assertThatCode(() -> PasswordPolicy.validate("correct horse 42", "parking-admin")).doesNotThrowAnyException();
    }

    @Test
    void rejectsShortPassword() {
        assertThatThrownBy(() -> PasswordPolicy.validate("Short123", "user"))
                .isInstanceOf(ApiException.class).hasMessageContaining("12");
    }

    @Test
    void rejectsPasswordWithoutDigits() {
        assertThatThrownBy(() -> PasswordPolicy.validate("onlylettershere", "user"))
                .isInstanceOf(ApiException.class).hasMessageContaining("digits");
    }

    @Test
    void rejectsPasswordWithoutLetters() {
        assertThatThrownBy(() -> PasswordPolicy.validate("123456789012", "user"))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void rejectsPasswordContainingUsername() {
        assertThatThrownBy(() -> PasswordPolicy.validate("Parking-Admin2026", "parking-admin"))
                .isInstanceOf(ApiException.class).hasMessageContaining("username");
    }

    @Test
    void generatedTemporaryPasswordsSatisfyThePolicy() {
        for (int i = 0; i < 1000; i++) {
            String password = Secrets.newTemporaryPassword();
            assertThatCode(() -> PasswordPolicy.validate(password, "some-user")).doesNotThrowAnyException();
        }
    }
}
