package com.smartcity.cli.validation;

import com.smartcity.common.utilities.DomainValidation;
import picocli.CommandLine.ITypeConverter;
import picocli.CommandLine.TypeConversionException;

/**
 * Validates stable, human-readable identifiers such as {@code EM-001} or
 * {@code HOSPITAL_02}. Delegates to the same rule used by domain models.
 */
public final class IdentifierConverter implements ITypeConverter<String> {

    @Override
    public String convert(String value) {
        try {
            return DomainValidation.requireIdentifier(value, "ID");
        } catch (IllegalArgumentException exception) {
            throw new TypeConversionException(exception.getMessage());
        }
    }
}
