package com.smartcity.cli.validation;

import org.junit.jupiter.api.Test;
import picocli.CommandLine.TypeConversionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NonBlankStringConverterTest {

    private final NonBlankStringConverter converter = new NonBlankStringConverter();

    @Test
    void trimsValidText() {
        assertEquals("hello", converter.convert("  hello  "));
    }

    @Test
    void rejectsBlankAndNullValues() {
        assertThrows(TypeConversionException.class, () -> converter.convert("   "));
        assertThrows(TypeConversionException.class, () -> converter.convert(null));
    }
}
