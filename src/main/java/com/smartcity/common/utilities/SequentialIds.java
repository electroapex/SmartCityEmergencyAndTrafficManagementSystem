package com.smartcity.common.utilities;

import java.util.Collection;
import java.util.Locale;
import java.util.Objects;

/**
 * Generates readable sequential identifiers such as {@code EM-001}.
 *
 * <p>IDs are derived from the existing collection: the highest numeric suffix
 * for the prefix is incremented. Non-conforming IDs are ignored.</p>
 */
public final class SequentialIds {

    private SequentialIds() {
    }

    public static String next(String prefix, Collection<String> existingIds, int width) {
        String normalizedPrefix = DomainValidation.requireText(prefix, "prefix");
        if (!normalizedPrefix.matches("[A-Za-z][A-Za-z0-9]*")) {
            throw new IllegalArgumentException("prefix must be alphanumeric and start with a letter");
        }
        if (width < 1) {
            throw new IllegalArgumentException("width must be positive");
        }
        Objects.requireNonNull(existingIds, "existingIds");

        String marker = normalizedPrefix + "-";
        int maximum = 0;
        for (String id : existingIds) {
            if (id == null || !id.startsWith(marker)) {
                continue;
            }
            try {
                maximum = Math.max(maximum, Integer.parseInt(id.substring(marker.length())));
            } catch (NumberFormatException ignored) {
                // Manual, non-sequential IDs do not participate in generation.
            }
        }
        return marker + String.format(Locale.ROOT, "%0" + width + "d", maximum + 1);
    }
}
