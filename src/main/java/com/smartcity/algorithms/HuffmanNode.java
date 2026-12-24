package com.smartcity.algorithms;

import java.util.Objects;

/**
 * One node of a custom Huffman tree.
 *
 * <p>Leaf nodes hold a Unicode code point symbol and its frequency; internal
 * nodes hold the summed frequency and non-null left/right children.</p>
 */
public final class HuffmanNode {

    private final Integer symbol;
    private final int frequency;
    private final HuffmanNode left;
    private final HuffmanNode right;
    private final int minSymbol;

    /** Creates a leaf node for one Unicode code point. */
    public HuffmanNode(int symbol, int frequency) {
        if (!Character.isValidCodePoint(symbol)
                || (symbol >= Character.MIN_SURROGATE && symbol <= Character.MAX_SURROGATE)) {
            throw new IllegalArgumentException("symbol must be a valid Unicode scalar value");
        }
        if (frequency <= 0) {
            throw new IllegalArgumentException("frequency must be positive (was " + frequency + ")");
        }
        this.symbol = symbol;
        this.frequency = frequency;
        this.left = null;
        this.right = null;
        this.minSymbol = symbol;
    }

    /** Creates an internal node whose frequency is the sum of its children. */
    public HuffmanNode(HuffmanNode left, HuffmanNode right) {
        this.left = Objects.requireNonNull(left, "left");
        this.right = Objects.requireNonNull(right, "right");
        this.symbol = null;
        this.frequency = left.frequency + right.frequency;
        this.minSymbol = Math.min(left.minSymbol, right.minSymbol);
    }

    public boolean isLeaf() {
        return symbol != null;
    }

    /** Unicode code point for a leaf, or {@code null} for an internal node. */
    public Integer symbol() {
        return symbol;
    }

    public int codePoint() {
        if (symbol == null) {
            throw new IllegalStateException("An internal Huffman node has no symbol");
        }
        return symbol;
    }

    public int frequency() {
        return frequency;
    }

    public HuffmanNode left() {
        return left;
    }

    public HuffmanNode right() {
        return right;
    }

    /** Smallest code point in this subtree, used as a deterministic heap tie-breaker. */
    public int minSymbol() {
        return minSymbol;
    }

    /** Human-readable symbol label for tree and code inspection. */
    public String displaySymbol() {
        if (symbol == null) {
            return "•";
        }
        int codePoint = symbol;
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
}
