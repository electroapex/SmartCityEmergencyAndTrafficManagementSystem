package com.smartcity.domain.models;

/**
 * Generated binary Huffman code for one Unicode code point.
 */
public record HuffmanCodeEntry(int codePoint, String code) {

    public HuffmanCodeEntry {
        if (!Character.isValidCodePoint(codePoint)
                || (codePoint >= Character.MIN_SURROGATE && codePoint <= Character.MAX_SURROGATE)) {
            throw new IllegalArgumentException(
                    "codePoint must be a valid Unicode scalar value (was " + codePoint + ")");
        }
        if (code == null || code.isEmpty()
                || !code.chars().allMatch(bit -> bit == '0' || bit == '1')) {
            throw new IllegalArgumentException("code must be a non-empty binary string");
        }
    }

    public String symbolText() {
        return switch (codePoint) {
            case ' ' -> "SPACE";
            case '\n' -> "\\n";
            case '\r' -> "\\r";
            case '\t' -> "\\t";
            default -> Character.isISOControl(codePoint)
                    ? String.format("U+%04X", codePoint)
                    : new String(Character.toChars(codePoint));
        };
    }

    public int codeLength() {
        return code.length();
    }
}
