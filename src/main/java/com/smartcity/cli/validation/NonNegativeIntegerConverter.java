package com.smartcity.cli.validation;

import picocli.CommandLine.ITypeConverter;
import picocli.CommandLine.TypeConversionException;

/**
 * Converts a non-negative base-10 integer.
 */
public final class NonNegativeIntegerConverter implements ITypeConverter<Integer> {

    @Override
    public Integer convert(String value) {
        final int parsed;
        try {
            parsed = Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new TypeConversionException("must be an integer (was '" + value + "')");
        }
        if (parsed < 0) {
            throw new TypeConversionException("must be zero or greater (was " + parsed + ")");
        }
        return parsed;
    }
}
