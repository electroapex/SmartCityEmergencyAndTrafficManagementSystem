package com.smartcity.cli.validation;

import org.junit.jupiter.api.Test;
import picocli.CommandLine.TypeConversionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NonNegativeIntegerConverterTest {

    private final NonNegativeIntegerConverter converter = new NonNegativeIntegerConverter();

    @Test
    void acceptsZeroAndPositiveValues() {
        assertEquals(0, converter.convert("0"));
        assertEquals(7, converter.convert("7"));
    }

    @Test
    void rejectsNegativeAndNonNumericValues() {
        assertThrows(TypeConversionException.class, () -> converter.convert("-1"));
        assertThrows(TypeConversionException.class, () -> converter.convert("abc"));
    }
}
