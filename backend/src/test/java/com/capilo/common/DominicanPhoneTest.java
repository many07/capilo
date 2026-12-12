package com.capilo.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Spec 003, research §9: Dominican account phones. */
class DominicanPhoneTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "809-555-1234     | 8095551234",
            "+1 809 555 1234  | 8095551234",
            "18095551234      | 8095551234",
            "(829) 555-1234   | 8295551234",
            "849.555.1234     | 8495551234",
            "8095551234       | 8095551234"})
    void acceptsDominicanFormats(String raw, String expected) {
        assertEquals(expected, DominicanPhone.normalize(raw));
    }

    @ParameterizedTest
    @ValueSource(strings = {"8005551234", "+34600000000", "809555123", "80955512345", "", "teléfono"})
    void rejectsOtherNumbers(String raw) {
        assertNull(DominicanPhone.normalize(raw));
    }

    @org.junit.jupiter.api.Test
    void rejectsNull() {
        assertNull(DominicanPhone.normalize(null));
    }
}
