package com.smartcity.domain.models;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Frequency of one Unicode code point in a UTF-8 message.
 *
 * <p>Symbols are stored as Unicode code points so supplementary characters
 * (for example emoji) are handled as a single symbol rather than as two
 * UTF-16 {@code char} units.</p>
 */
public record HuffmanFrequency(int codePoint, int frequency) {

    public HuffmanFrequency {
        if (!Character.isValidCodePoint(codePoint)
                || (codePoint >= Character.MIN_SURROGATE && codePoint <= Character.MAX_SURROGATE)) {
            throw new IllegalArgumentException(
                    "codePoint must be a valid Unicode scalar value (was " + codePoint + ")");
        }
        if (frequency <= 0) {
            throw new IllegalArgumentException(
                    "frequency must be positive (was " + frequency + ")");
        }
    }

    public double probability(int totalFrequency) {
        if (totalFrequency <= 0) {
            throw new IllegalArgumentException("totalFrequency must be positive");
        }
        return (double) frequency / totalFrequency;
    }

    /** Human-readable symbol for terminals; whitespace and controls are labelled. */
    public String displaySymbol() {
        return switch (codePoint) {
            case ' ' -> "SPACE";
            case '\n' -> "\\n";
            case '\r' -> "\\r";
            case '\t' -> "\\t";
            default -> Character.isISOControl(codePoint)
                    ? codePointLabel()
                    : new String(Character.toChars(codePoint));
        };
    }

    /** Code point in {@code U+XXXX} / {@code U+XXXXXX} form. */
    public String codePointLabel() {
        return String.format("U+%04X", codePoint);
    }

    /** UTF-8 representation of this symbol. */
    public String utf8Text() {
        return new String(Character.toChars(codePoint));
    }

    /** Number of UTF-8 bytes this symbol occupies. */
    public int utf8Bytes() {
        return utf8Text().getBytes(StandardCharsets.UTF_8).length;
    }

    public String utf8Hex() {
        byte[] bytes = utf8Text().getBytes(StandardCharsets.UTF_8);
        StringBuilder hex = new StringBuilder();
        for (int index = 0; index < bytes.length; index++) {
            if (index > 0) {
                hex.append(' ');
            }
            hex.append(String.format("%02X", bytes[index] & 0xFF));
        }
        return hex.toString();
    }

    public static int compareByFrequencyDescending(
            HuffmanFrequency first, HuffmanFrequency second) {
        Objects.requireNonNull(first, "first");
        Objects.requireNonNull(second, "second");
        int byFrequency = Integer.compare(second.frequency(), first.frequency());
        return byFrequency != 0 ? byFrequency : Integer.compare(first.codePoint(), second.codePoint());
    }
}
