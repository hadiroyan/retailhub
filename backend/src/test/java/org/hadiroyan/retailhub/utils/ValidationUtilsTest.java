package org.hadiroyan.retailhub.utils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.hadiroyan.retailhub.exception.InvalidEmailFormatException;
import org.hadiroyan.retailhub.exception.ValidationException;
import org.hadiroyan.retailhub.exception.WeakPasswordException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ValidationUtilsTest {

    // normalizeEmail()
    @Test
    void should_trim_and_lowercase_email() {
        assertEquals("user@mail.com", ValidationUtils.normalizeEmail("  User@Mail.COM "));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = { "", "   " })
    void should_reject_empty_email(String email) {
        assertThrows(ValidationException.class, () -> ValidationUtils.normalizeEmail(email));
    }

    // validateEmail()
    @ParameterizedTest
    @ValueSource(strings = { "user@mail.com", "first.last+tag@sub.mail.co.id" })
    void should_accept_valid_email(String email) {
        assertDoesNotThrow(() -> ValidationUtils.validateEmail(email));
    }

    @ParameterizedTest
    @ValueSource(strings = { "plain", "user@mail", "@mail.com", "user name@mail.com" })
    void should_reject_invalid_email_format(String email) {
        assertThrows(InvalidEmailFormatException.class, () -> ValidationUtils.validateEmail(email));
    }

    @Test
    void should_reject_email_longer_than_255_characters() {
        String email = "a".repeat(250) + "@mail.com";

        assertThrows(ValidationException.class, () -> ValidationUtils.validateEmail(email));
    }

    // normalizeAndValidateEmail()
    @Test
    void should_return_normalized_email_when_valid() {
        assertEquals("user@mail.com", ValidationUtils.normalizeAndValidateEmail(" USER@mail.com "));
    }

    @Test
    void should_reject_invalid_email_after_normalizing() {
        assertThrows(InvalidEmailFormatException.class,
                () -> ValidationUtils.normalizeAndValidateEmail(" not-an-email "));
    }

    // validatePassword()
    @Test
    void should_accept_password_at_length_limits() {
        assertDoesNotThrow(() -> ValidationUtils.validatePassword("a".repeat(8)));
        assertDoesNotThrow(() -> ValidationUtils.validatePassword("a".repeat(72)));
    }

    @Test
    void should_reject_password_outside_length_limits() {
        assertThrows(ValidationException.class, () -> ValidationUtils.validatePassword(null));
        assertThrows(ValidationException.class, () -> ValidationUtils.validatePassword(""));
        assertThrows(WeakPasswordException.class, () -> ValidationUtils.validatePassword("a".repeat(7)));
        assertThrows(ValidationException.class, () -> ValidationUtils.validatePassword("a".repeat(73)));
        // 37 characters, 74 bytes
        assertThrows(ValidationException.class, () -> ValidationUtils.validatePassword("\u00e9".repeat(37)));
    }

    // validateFullName()
    @Test
    void should_accept_valid_full_name() {
        assertDoesNotThrow(() -> ValidationUtils.validateFullName("Al"));
        assertDoesNotThrow(() -> ValidationUtils.validateFullName("a".repeat(255)));
    }

    @Test
    void should_reject_invalid_full_name() {
        assertThrows(ValidationException.class, () -> ValidationUtils.validateFullName(null));
        assertThrows(ValidationException.class, () -> ValidationUtils.validateFullName("   "));
        assertThrows(ValidationException.class, () -> ValidationUtils.validateFullName(" A "));
        assertThrows(ValidationException.class, () -> ValidationUtils.validateFullName("a".repeat(256)));
    }

    // normalizeFullName()
    @Test
    void should_trim_full_name() {
        assertEquals("Budi Santoso", ValidationUtils.normalizeFullName("  Budi Santoso "));
    }

    @Test
    void should_return_null_when_full_name_is_null() {
        assertNull(ValidationUtils.normalizeFullName(null));
    }

    // validateNotBlank()
    @Test
    void should_accept_non_blank_value() {
        assertDoesNotThrow(() -> ValidationUtils.validateNotBlank("value", "Name"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = { "", "  " })
    void should_reject_blank_value(String value) {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> ValidationUtils.validateNotBlank(value, "Name"));

        assertEquals("Name is required", exception.getMessage());
    }

    // validateLength()
    @Test
    void should_accept_length_inside_limits() {
        assertDoesNotThrow(() -> ValidationUtils.validateLength("ab", "Code", 2, 4));
        assertDoesNotThrow(() -> ValidationUtils.validateLength("abcd", "Code", 2, 4));
        assertDoesNotThrow(() -> ValidationUtils.validateLength(null, "Code", 2, 4));
    }

    @ParameterizedTest
    @ValueSource(strings = { "a", "abcde" })
    void should_reject_length_outside_limits(String value) {
        assertThrows(ValidationException.class, () -> ValidationUtils.validateLength(value, "Code", 2, 4));
    }
}
