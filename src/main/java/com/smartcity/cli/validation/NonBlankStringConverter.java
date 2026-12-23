package com.smartcity.cli.validation;

import picocli.CommandLine.ITypeConverter;
import picocli.CommandLine.TypeConversionException;

/**
 * Trims a string and rejects empty or whitespace-only values.
 */
public final class NonBlankStringConverter implements ITypeConverter<String> {

    @Override
    public String convert(String value) {
        String candidate = value == null ? "" : value.trim();
        if (candidate.isEmpty()) {
            throw new TypeConversionException("must not be blank");
        }
        return candidate;
    }
}
