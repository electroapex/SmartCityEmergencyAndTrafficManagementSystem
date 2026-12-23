package com.smartcity.cli.validation;

import org.junit.jupiter.api.Test;
import picocli.CommandLine.TypeConversionException;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class IsoDateConverterTest {

    private final IsoDateConverter converter = new IsoDateConverter();

    @Test
    void acceptsIsoDates() {
        assertEquals(LocalDate.of(2026, 12, 31), converter.convert("2026-12-31"));
    }

    @Test
    void rejectsOtherDateFormats() {
        assertThrows(TypeConversionException.class, () -> converter.convert("31-12-2026"));
    }
}
