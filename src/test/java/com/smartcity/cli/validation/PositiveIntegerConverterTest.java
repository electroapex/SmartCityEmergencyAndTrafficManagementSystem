package com.smartcity.cli.validation;

import org.junit.jupiter.api.Test;
import picocli.CommandLine.TypeConversionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PositiveIntegerConverterTest {

    private final PositiveIntegerConverter converter = new PositiveIntegerConverter();

    @Test
    void acceptsPositiveIntegers() {
        assertEquals(5, converter.convert("5"));
    }

    @Test
    void rejectsZero() {
        TypeConversionException exception = assertThrows(
                TypeConversionException.class, () -> converter.convert("0"));
        assertTrue(exception.getMessage().contains("greater than zero"));
    }

    @Test
    void rejectsNonNumericValues() {
        TypeConversionException exception = assertThrows(
                TypeConversionException.class, () -> converter.convert("many"));
        assertTrue(exception.getMessage().contains("integer"));
    }
}
