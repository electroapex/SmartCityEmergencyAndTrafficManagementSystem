package com.smartcity.algorithms;

import com.smartcity.domain.models.HuffmanCodeEntry;
import com.smartcity.domain.models.HuffmanMessageRecord;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Hand-written Huffman decoder using a rebuilt {@link HuffmanTree}.
 *
 * <p>Decoding walks the tree from root to leaf for each bit. Invalid symbols,
 * empty input for a non-empty tree, incomplete trailing codes and decoded
 * symbol-count mismatches raise {@link IllegalArgumentException} with a clear
 * message rather than returning corrupted text. Decoding is O(n) for n bits
 * (bounded by the code depth) and uses O(k) space to rebuild the tree from the
 * stored frequency table.</p>
 */
public final class HuffmanDecoder {

    /**
     * Decodes a stored message record by rebuilding its Huffman tree from the
     * persisted frequency table and checking the stored code table matches.
     */
    public String decode(HuffmanMessageRecord record) {
        Objects.requireNonNull(record, "record");
        if (record.originalMessage().isEmpty()) {
            return "";
        }
        HuffmanTree tree = HuffmanTree.build(record.frequencies());
        Map<Integer, String> rebuiltCodes = tree.codeMap();
        Map<Integer, String> storedCodes = new HashMap<>();
        for (HuffmanCodeEntry entry : record.codes()) {
            storedCodes.put(entry.codePoint(), entry.code());
        }
        if (!rebuiltCodes.equals(storedCodes)) {
            throw new IllegalArgumentException(
                    "Stored Huffman code table is inconsistent with its frequency table.");
        }
        String decoded = decode(tree, record.encodedBits());
        if (!decoded.equals(record.originalMessage())) {
            throw new IllegalArgumentException(
                    "Decoded message does not match the stored original message.");
        }
        return decoded;
    }

    /** Decodes raw bits with the supplied Huffman tree, validating the bit stream. */
    public String decode(HuffmanTree tree, String encodedBits) {
        Objects.requireNonNull(tree, "tree");
        Objects.requireNonNull(encodedBits, "encodedBits");
        if (tree.isEmpty()) {
            if (encodedBits.isEmpty()) {
                return "";
            }
            throw new IllegalArgumentException(
                    "Encoded bit sequence provided but the Huffman tree is empty.");
        }
        if (encodedBits.isEmpty()) {
            throw new IllegalArgumentException(
                    "Encoded bit sequence is empty for a non-empty Huffman tree.");
        }
        for (int index = 0; index < encodedBits.length(); index++) {
            char bit = encodedBits.charAt(index);
            if (bit != '0' && bit != '1') {
                throw new IllegalArgumentException(
                        "Invalid bit '" + bit + "' at position " + index
                                + "; only 0 and 1 are allowed.");
            }
        }
        HuffmanNode root = tree.root();
        if (root.isLeaf()) {
            return decodeSingleSymbol(root, encodedBits);
        }
        StringBuilder decoded = new StringBuilder();
        int symbolCount = 0;
        HuffmanNode current = root;
        for (int index = 0; index < encodedBits.length(); index++) {
            current = encodedBits.charAt(index) == '0' ? current.left() : current.right();
            if (current == null) {
                throw new IllegalArgumentException(
                        "Encoded bit sequence walks past a missing child at position " + index + ".");
            }
            if (current.isLeaf()) {
                decoded.appendCodePoint(current.codePoint());
                symbolCount++;
                current = root;
            }
        }
        if (current != root) {
            throw new IllegalArgumentException(
                    "Incomplete encoded bit sequence: it ends in the middle of a Huffman code.");
        }
        if (symbolCount != root.frequency()) {
            throw new IllegalArgumentException(
                    "Decoded symbol count " + symbolCount
                            + " does not match the expected frequency " + root.frequency() + ".");
        }
        return decoded.toString();
    }

    private String decodeSingleSymbol(HuffmanNode root, String encodedBits) {
        for (int index = 0; index < encodedBits.length(); index++) {
            if (encodedBits.charAt(index) != '0') {
                throw new IllegalArgumentException(
                        "Invalid bit '" + encodedBits.charAt(index) + "' at position " + index
                                + " for a single-symbol Huffman tree.");
            }
        }
        if (encodedBits.length() != root.frequency()) {
            throw new IllegalArgumentException(
                    "Decoded symbol count " + encodedBits.length()
                            + " does not match the expected frequency " + root.frequency() + ".");
        }
        String symbol = new String(Character.toChars(root.codePoint()));
        return symbol.repeat(encodedBits.length());
    }
}
