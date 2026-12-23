package com.smartcity.common.utilities;

import java.time.Instant;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Dependency-free validation shared by domain models and CLI converters.
 *
 * <p>Keeping the rules here guarantees that an identifier accepted by the CLI
 * is also accepted by the domain, and vice versa.</p>
 */
public final class DomainValidation {

    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z0-9][A-Za-z0-9_-]{1,63}");
    private static final int MINIMUM_CONTACT_DIGITS = 5;

    private DomainValidation() {
    }

    /**
     * Requires non-null text, trims it, and rejects blank values.
     */
    public static String requireText(String value, String field) {
        Objects.requireNonNull(value, field);
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return trimmed;
    }

    /**
     * Requires a stable identifier: 2-64 characters of letters, digits,
     * hyphen or underscore, starting with a letter or digit.
     */
    public static String requireIdentifier(String value, String field) {
        String trimmed = requireText(value, field);
        if (!IDENTIFIER.matcher(trimmed).matches()) {
            throw new IllegalArgumentException(
                    field + " must be 2-64 characters using letters, digits, '-' or '_'");
        }
        return trimmed;
    }

    /**
     * Requires non-blank contact text containing at least five digits.
     * Formatting characters such as spaces, '+', '-', '(' and ')' are allowed.
     */
    public static String requireContactNumber(String value, String field) {
        String trimmed = requireText(value, field);
        long digits = trimmed.chars().filter(Character::isDigit).count();
        if (digits < MINIMUM_CONTACT_DIGITS) {
            throw new IllegalArgumentException(
                    field + " must contain at least " + MINIMUM_CONTACT_DIGITS + " digits");
        }
        return trimmed;
    }

    public static int requireRange(int value, int minimum, int maximum, String field) {
        if (value < minimum || value > maximum) {
            throw new IllegalArgumentException(
                    field + " must be between " + minimum + " and " + maximum + " (was " + value + ")");
        }
        return value;
    }

    public static int requirePositive(int value, String field) {
        if (value <= 0) {
            throw new IllegalArgumentException(field + " must be greater than zero (was " + value + ")");
        }
        return value;
    }

    public static int requireNonNegative(int value, String field) {
        if (value < 0) {
            throw new IllegalArgumentException(field + " must be zero or greater (was " + value + ")");
        }
        return value;
    }

    public static long requireNonNegative(long value, String field) {
        if (value < 0) {
            throw new IllegalArgumentException(field + " must be zero or greater (was " + value + ")");
        }
        return value;
    }

    public static double requirePositiveFinite(double value, String field) {
        if (!Double.isFinite(value) || value <= 0) {
            throw new IllegalArgumentException(
                    field + " must be a positive finite number (was " + value + ")");
        }
        return value;
    }

    public static double requireNonNegativeFinite(double value, String field) {
        if (!Double.isFinite(value) || value < 0) {
            throw new IllegalArgumentException(
                    field + " must be a non-negative finite number (was " + value + ")");
        }
        return value;
    }

    public static Instant requireTimestamp(Instant value, String field) {
        return Objects.requireNonNull(value, field);
    }
}
