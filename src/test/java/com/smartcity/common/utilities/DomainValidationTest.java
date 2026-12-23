package com.smartcity.common.utilities;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DomainValidationTest {

    @Test
    void trimsRequiredTextAndRejectsBlankValues() {
        assertEquals("abc", DomainValidation.requireText("  abc  ", "field"));
        assertThrows(IllegalArgumentException.class, () -> DomainValidation.requireText("   ", "field"));
        assertThrows(NullPointerException.class, () -> DomainValidation.requireText(null, "field"));
    }

    @Test
    void validatesIdentifiers() {
        assertEquals("EM-001", DomainValidation.requireIdentifier(" EM-001 ", "id"));
        assertThrows(IllegalArgumentException.class, () -> DomainValidation.requireIdentifier("bad id", "id"));
        assertThrows(IllegalArgumentException.class, () -> DomainValidation.requireIdentifier("a", "id"));
        assertThrows(IllegalArgumentException.class, () -> DomainValidation.requireIdentifier("-leading", "id"));
    }

    @Test
    void validatesContactNumbersByDigitCount() {
        assertEquals("+92 300 1234567",
                DomainValidation.requireContactNumber("+92 300 1234567", "phone"));
        assertThrows(IllegalArgumentException.class,
                () -> DomainValidation.requireContactNumber("12-3", "phone"));
    }

    @Test
    void validatesRanges() {
        assertEquals(5, DomainValidation.requireRange(5, 1, 10, "score"));
        assertThrows(IllegalArgumentException.class, () -> DomainValidation.requireRange(0, 1, 10, "score"));
        assertThrows(IllegalArgumentException.class, () -> DomainValidation.requireRange(11, 1, 10, "score"));
    }

    @Test
    void validatesPositiveAndNonNegativeNumbers() {
        assertEquals(3, DomainValidation.requirePositive(3, "n"));
        assertThrows(IllegalArgumentException.class, () -> DomainValidation.requirePositive(0, "n"));

        assertEquals(0, DomainValidation.requireNonNegative(0, "n"));
        assertThrows(IllegalArgumentException.class, () -> DomainValidation.requireNonNegative(-1, "n"));

        assertEquals(0L, DomainValidation.requireNonNegative(0L, "n"));
        assertThrows(IllegalArgumentException.class, () -> DomainValidation.requireNonNegative(-1L, "n"));

        assertEquals(1.5, DomainValidation.requirePositiveFinite(1.5, "x"));
        assertThrows(IllegalArgumentException.class, () -> DomainValidation.requirePositiveFinite(0, "x"));
        assertThrows(IllegalArgumentException.class, () -> DomainValidation.requirePositiveFinite(Double.NaN, "x"));
        assertThrows(IllegalArgumentException.class,
                () -> DomainValidation.requirePositiveFinite(Double.POSITIVE_INFINITY, "x"));

        assertEquals(0.0, DomainValidation.requireNonNegativeFinite(0, "x"));
        assertThrows(IllegalArgumentException.class,
                () -> DomainValidation.requireNonNegativeFinite(-0.1, "x"));
    }

    @Test
    void validatesTimestamps() {
        Instant now = Instant.now();
        assertSame(now, DomainValidation.requireTimestamp(now, "at"));
        assertThrows(NullPointerException.class, () -> DomainValidation.requireTimestamp(null, "at"));
    }
}
