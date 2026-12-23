package com.smartcity.cli.validation;

import picocli.CommandLine.ITypeConverter;
import picocli.CommandLine.TypeConversionException;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Converts an ISO-8601 calendar date such as {@code 2026-12-31}.
 */
public final class IsoDateConverter implements ITypeConverter<LocalDate> {

    @Override
    public LocalDate convert(String value) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            throw new TypeConversionException(
                    "must be an ISO-8601 date such as 2026-12-31 (was '" + value + "')");
        }
    }
}
