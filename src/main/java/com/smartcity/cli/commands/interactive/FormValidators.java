package com.smartcity.cli.commands.interactive;

import com.smartcity.common.utilities.DomainValidation;

import java.util.function.Function;

/**
 * Validators shared by interactive forms. Each returns {@code null} when the
 * value is valid, or a short user-facing error message.
 */
public final class FormValidators {

    private FormValidators() {
    }

    public static Function<String, String> positiveInteger() {
        return value -> {
            try {
                return Integer.parseInt(value) > 0 ? null : "Must be greater than zero";
            } catch (NumberFormatException exception) {
                return "Must be an integer";
            }
        };
    }

    public static Function<String, String> nonNegativeInteger() {
        return value -> {
            try {
                return Integer.parseInt(value) >= 0 ? null : "Must be zero or greater";
            } catch (NumberFormatException exception) {
                return "Must be an integer";
            }
        };
    }

    public static Function<String, String> integerRange(int minimum, int maximum) {
        return value -> {
            try {
                int parsed = Integer.parseInt(value);
                if (parsed < minimum || parsed > maximum) {
                    return "Must be between " + minimum + " and " + maximum;
                }
                return null;
            } catch (NumberFormatException exception) {
                return "Must be an integer";
            }
        };
    }

    public static Function<String, String> positiveDecimal() {
        return value -> {
            try {
                double parsed = Double.parseDouble(value);
                return Double.isFinite(parsed) && parsed > 0
                        ? null
                        : "Must be a positive number";
            } catch (NumberFormatException exception) {
                return "Must be a number";
            }
        };
    }

    public static Function<String, String> optionalPositiveDecimal() {
        return value -> value.isBlank() ? null : positiveDecimal().apply(value);
    }

    public static Function<String, String> optionalNonNegative() {
        return value -> value.isBlank() ? null : nonNegativeInteger().apply(value);
    }

    public static Function<String, String> identifier() {
        return value -> {
            try {
                DomainValidation.requireIdentifier(value, "Value");
                return null;
            } catch (IllegalArgumentException exception) {
                return exception.getMessage();
            }
        };
    }

    public static Function<String, String> contactNumber() {
        return value -> {
            try {
                DomainValidation.requireContactNumber(value, "Contact");
                return null;
            } catch (IllegalArgumentException exception) {
                return exception.getMessage();
            }
        };
    }
}
