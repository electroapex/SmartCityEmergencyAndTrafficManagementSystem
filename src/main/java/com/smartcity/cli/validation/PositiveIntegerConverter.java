package com.smartcity.cli.validation;

import picocli.CommandLine.ITypeConverter;
import picocli.CommandLine.TypeConversionException;

/**
 * Converts an option value to a positive integer, producing a concise usage
 * error for malformed or non-positive input.
 */
public final class PositiveIntegerConverter implements ITypeConverter<Integer> {

    @Override
    public Integer convert(String value) {
        final int parsed;
        try {
            parsed = Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new TypeConversionException("must be an integer (was '" + value + "')");
        }
        if (parsed <= 0) {
            throw new TypeConversionException("must be greater than zero (was " + parsed + ")");
        }
        return parsed;
    }
}
