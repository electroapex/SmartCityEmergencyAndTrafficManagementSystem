package com.smartcity.cli.validation;

import org.junit.jupiter.api.Test;
import picocli.CommandLine.TypeConversionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class IdentifierConverterTest {

    private final IdentifierConverter converter = new IdentifierConverter();

    @Test
    void acceptsStableIdentifiers() {
        assertEquals("EM-001", converter.convert(" EM-001 "));
        assertEquals("hospital_02", converter.convert("hospital_02"));
    }

    @Test
    void rejectsBlankAndTooShortValues() {
        assertThrows(TypeConversionException.class, () -> converter.convert(" "));
        assertThrows(TypeConversionException.class, () -> converter.convert("a"));
    }

    @Test
    void rejectsSpacesAndLeadingPunctuation() {
        assertThrows(TypeConversionException.class, () -> converter.convert("not a valid id!"));
        assertThrows(TypeConversionException.class, () -> converter.convert("-leading"));
    }

    @Test
    void rejectsOverlongValues() {
        assertThrows(TypeConversionException.class, () -> converter.convert("x".repeat(65)));
    }
}
