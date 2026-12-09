package com.placementhub.auth.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.placementhub.common.error.Errors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordPolicyTest {

    private final PasswordPolicy policy = new PasswordPolicy();

    @Test
    void acceptsLongUncommonPassword() {
        assertThatCode(() -> policy.validate("correct horse battery", "asha@example.edu")).doesNotThrowAnyException();
    }

    @Test
    void acceptsExactlyMinimumLength() {
        assertThatCode(() -> policy.validate("k9#Lm2!vQz", "asha@example.edu")).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"short", "k9#Lm2!vQ"}) // 9 characters = one below the minimum
    void rejectsTooShort(String password) {
        assertThatThrownBy(() -> policy.validate(password, "asha@example.edu"))
                .isInstanceOf(Errors.InvalidInput.class)
                .hasMessageContaining("at least 10");
    }

    @Test
    void rejectsMoreThan72Bytes() {
        // 25 three-byte characters = 75 bytes, but only 25 characters long
        String password = "€".repeat(25);
        assertThatThrownBy(() -> policy.validate(password, "asha@example.edu"))
                .isInstanceOf(Errors.InvalidInput.class)
                .hasMessageContaining("72 bytes");
    }

    @Test
    void accepts72AsciiBytes() {
        assertThatCode(() -> policy.validate("aB3$".repeat(18), "asha@example.edu")).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {"password123", "PASSWORD123", "1234567890", "qwertyuiop"})
    void rejectsCommonPasswordsCaseInsensitively(String password) {
        assertThatThrownBy(() -> policy.validate(password, "asha@example.edu"))
                .isInstanceOf(Errors.InvalidInput.class)
                .hasMessageContaining("too common");
    }

    @Test
    void rejectsPasswordEqualToEmailLocalPart() {
        assertThatThrownBy(() -> policy.validate("asha.sharma2027", "Asha.Sharma2027@example.edu"))
                .isInstanceOf(Errors.InvalidInput.class)
                .hasMessageContaining("email");
    }
}
