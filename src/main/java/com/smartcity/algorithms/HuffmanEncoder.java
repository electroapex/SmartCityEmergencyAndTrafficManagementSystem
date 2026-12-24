package com.smartcity.algorithms;

import com.smartcity.domain.models.HuffmanCodeEntry;
import com.smartcity.domain.models.HuffmanFrequency;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.StringJoiner;

/**
 * Hand-written Huffman encoder.
 *
 * <p>Messages are interpreted as Unicode code point sequences and measured in
 * UTF-8 bytes. The encoded bit stream is a binary string; payload size is
 * {@code ceil(bitCount / 8)} bytes. The frequency/code metadata is measured as
 * the UTF-8 byte length of the compact table string
 * {@code "<symbol>=<frequency>:<code>;"} repeated for every symbol in code
 * point order, so payload and total-storage compression are reported
 * separately and honestly.</p>
 */
public final class HuffmanEncoder {

    /** Full encoding output including the in-memory tree used to generate it. */
    public record EncodingResult(
            String originalMessage,
            String encodedBits,
            List<HuffmanFrequency> frequencies,
            List<HuffmanCodeEntry> codes,
            int originalSizeBytes,
            int encodedPayloadBytes,
            int metadataBytes,
            HuffmanTree tree) {

        public EncodingResult {
            Objects.requireNonNull(originalMessage, "originalMessage");
            Objects.requireNonNull(encodedBits, "encodedBits");
            frequencies = List.copyOf(Objects.requireNonNull(frequencies, "frequencies"));
            codes = List.copyOf(Objects.requireNonNull(codes, "codes"));
            Objects.requireNonNull(tree, "tree");
        }
    }

    /** Builds the frequency table for a message, sorted by frequency descending. */
    public List<HuffmanFrequency> frequencyTable(String message) {
        Objects.requireNonNull(message, "message");
        Map<Integer, Integer> counts = new HashMap<>();
        for (int index = 0; index < message.length(); ) {
            int codePoint = message.codePointAt(index);
            counts.merge(codePoint, 1, Integer::sum);
            index += Character.charCount(codePoint);
        }
        List<HuffmanFrequency> table = new ArrayList<>();
        for (Map.Entry<Integer, Integer> entry : counts.entrySet()) {
            table.add(new HuffmanFrequency(entry.getKey(), entry.getValue()));
        }
        table.sort(HuffmanFrequency::compareByFrequencyDescending);
        return List.copyOf(table);
    }

    /** Builds the Huffman tree for a message using the custom min-heap. */
    public HuffmanTree buildTree(String message) {
        return HuffmanTree.build(frequencyTable(message));
    }

    /** Encodes a message into a binary Huffman bit sequence with all metadata. */
    public EncodingResult encode(String message) {
        Objects.requireNonNull(message, "message");
        List<HuffmanFrequency> frequencies = frequencyTable(message);
        HuffmanTree tree = HuffmanTree.build(frequencies);
        List<HuffmanCodeEntry> codes = tree.codes();
        Map<Integer, String> codeMap = new HashMap<>();
        for (HuffmanCodeEntry entry : codes) {
            codeMap.put(entry.codePoint(), entry.code());
        }
        StringBuilder bits = new StringBuilder();
        for (int index = 0; index < message.length(); ) {
            int codePoint = message.codePointAt(index);
            bits.append(codeMap.get(codePoint));
            index += Character.charCount(codePoint);
        }
        String encodedBits = bits.toString();
        int originalBytes = message.getBytes(StandardCharsets.UTF_8).length;
        int payloadBytes = (encodedBits.length() + 7) / 8;
        int metadataBytes = metadataSizeBytes(frequencies, codes);
        return new EncodingResult(
                message,
                encodedBits,
                frequencies,
                codes,
                originalBytes,
                payloadBytes,
                metadataBytes,
                tree);
    }

    /**
     * Compact metadata representation: for each symbol in code point order,
     * {@code "<symbol>=<frequency>:<code>;"}. Empty tables produce an empty
     * string (0 bytes).
     */
    public static String metadataRepresentation(
            List<HuffmanFrequency> frequencies, List<HuffmanCodeEntry> codes) {
        Objects.requireNonNull(frequencies, "frequencies");
        Objects.requireNonNull(codes, "codes");
        if (frequencies.isEmpty()) {
            return "";
        }
        Map<Integer, String> codeMap = new HashMap<>();
        for (HuffmanCodeEntry entry : codes) {
            codeMap.put(entry.codePoint(), entry.code());
        }
        List<HuffmanFrequency> ordered = new ArrayList<>(frequencies);
        ordered.sort(Comparator.comparingInt(HuffmanFrequency::codePoint));
        StringJoiner joiner = new StringJoiner("");
        for (HuffmanFrequency frequency : ordered) {
            String code = codeMap.get(frequency.codePoint());
            if (code == null) {
                throw new IllegalArgumentException(
                        "Missing code for " + frequency.codePointLabel());
            }
            joiner.add(frequency.utf8Text())
                    .add("=").add(Integer.toString(frequency.frequency()))
                    .add(":").add(code)
                    .add(";");
        }
        return joiner.toString();
    }

    /** UTF-8 byte size of the compact frequency/code metadata table. */
    public static int metadataSizeBytes(
            List<HuffmanFrequency> frequencies, List<HuffmanCodeEntry> codes) {
        return metadataRepresentation(frequencies, codes).getBytes(StandardCharsets.UTF_8).length;
    }
}
