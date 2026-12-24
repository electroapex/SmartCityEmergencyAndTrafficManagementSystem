package com.smartcity.domain.models;

import com.smartcity.common.utilities.DomainValidation;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Persisted Huffman message record with the original text, encoded bit stream,
 * frequency table, generated codes and clearly separated size measurements.
 *
 * <p>Measurement model (all sizes in bytes):</p>
 * <ul>
 *   <li>{@code originalSizeBytes} is the UTF-8 byte length of the original
 *       emergency message.</li>
 *   <li>{@code encodedPayloadBytes} is {@code ceil(bitCount / 8)} for the
 *       binary payload.</li>
 *   <li>{@code metadataBytes} is the UTF-8 byte length of the compact coding
 *       table {@code "<symbol>=<frequency>:<code>;"} for every symbol.</li>
 *   <li>Total stored size is {@code encodedPayloadBytes + metadataBytes}.</li>
 * </ul>
 */
public record HuffmanMessageRecord(
        String messageId,
        String originalMessage,
        String encodedBits,
        List<HuffmanFrequency> frequencies,
        List<HuffmanCodeEntry> codes,
        int originalSizeBytes,
        int encodedPayloadBytes,
        int metadataBytes,
        Instant createdAt) {

    public HuffmanMessageRecord {
        messageId = DomainValidation.requireIdentifier(messageId, "messageId");
        originalMessage = Objects.requireNonNull(originalMessage, "originalMessage");
        encodedBits = Objects.requireNonNull(encodedBits, "encodedBits");
        frequencies = List.copyOf(Objects.requireNonNull(frequencies, "frequencies"));
        codes = List.copyOf(Objects.requireNonNull(codes, "codes"));
        if (originalSizeBytes < 0) {
            throw new IllegalArgumentException("originalSizeBytes must not be negative");
        }
        if (encodedPayloadBytes < 0) {
            throw new IllegalArgumentException("encodedPayloadBytes must not be negative");
        }
        if (metadataBytes < 0) {
            throw new IllegalArgumentException("metadataBytes must not be negative");
        }
        createdAt = DomainValidation.requireTimestamp(createdAt, "createdAt");

        int expectedOriginalBytes = originalMessage.getBytes(StandardCharsets.UTF_8).length;
        if (originalSizeBytes != expectedOriginalBytes) {
            throw new IllegalArgumentException(
                    "originalSizeBytes must equal the UTF-8 byte length of the message");
        }
        int expectedPayloadBytes = (encodedBits.length() + 7) / 8;
        if (encodedPayloadBytes != expectedPayloadBytes) {
            throw new IllegalArgumentException(
                    "encodedPayloadBytes must equal ceil(bitCount / 8)");
        }
        if (originalMessage.isEmpty()) {
            if (!encodedBits.isEmpty() || !frequencies.isEmpty() || !codes.isEmpty()
                    || metadataBytes != 0) {
                throw new IllegalArgumentException(
                        "An empty message must not have bits, frequency/code entries or metadata");
            }
        } else {
            if (encodedBits.isEmpty()
                    || !encodedBits.chars().allMatch(bit -> bit == '0' || bit == '1')) {
                throw new IllegalArgumentException("encodedBits must be a non-empty binary string");
            }
            if (frequencies.isEmpty() || codes.size() != frequencies.size()) {
                throw new IllegalArgumentException(
                        "A non-empty message needs matching frequency and code tables");
            }
            validateTables(originalMessage, encodedBits, frequencies, codes);
        }
    }

    public int totalCompressedBytes() {
        return encodedPayloadBytes + metadataBytes;
    }

    public int messageCodePoints() {
        return originalMessage.codePointCount(0, originalMessage.length());
    }

    public int uniqueSymbols() {
        return frequencies.size();
    }

    public int encodedBitCount() {
        return encodedBits.length();
    }

    public double averageBitsPerSymbol() {
        int count = messageCodePoints();
        return count == 0 ? 0.0 : (double) encodedBits.length() / count;
    }

    /** Original bytes divided by encoded payload bytes; 0 for an empty message. */
    public double payloadCompressionRatio() {
        return encodedPayloadBytes == 0
                ? 0.0
                : (double) originalSizeBytes / encodedPayloadBytes;
    }

    /** Original bytes divided by payload plus frequency/code metadata bytes. */
    public double totalCompressionRatio() {
        int total = totalCompressedBytes();
        return total == 0 ? 0.0 : (double) originalSizeBytes / total;
    }

    public int payloadBytesSaved() {
        return originalSizeBytes - encodedPayloadBytes;
    }

    public int totalBytesSaved() {
        return originalSizeBytes - totalCompressedBytes();
    }

    public double payloadSpaceSavedPercent() {
        return originalSizeBytes == 0
                ? 0.0
                : 100.0 * payloadBytesSaved() / originalSizeBytes;
    }

    public double totalSpaceSavedPercent() {
        return originalSizeBytes == 0
                ? 0.0
                : 100.0 * totalBytesSaved() / originalSizeBytes;
    }

    public boolean totalStorageIsSmaller() {
        return totalCompressedBytes() < originalSizeBytes;
    }

    private static void validateTables(
            String message,
            String encodedBits,
            List<HuffmanFrequency> frequencies,
            List<HuffmanCodeEntry> codes) {
        Map<Integer, Integer> actualCounts = new HashMap<>();
        for (int index = 0; index < message.length(); ) {
            int codePoint = message.codePointAt(index);
            actualCounts.merge(codePoint, 1, Integer::sum);
            index += Character.charCount(codePoint);
        }

        Map<Integer, Integer> statedCounts = new HashMap<>();
        Set<Integer> seen = new HashSet<>();
        for (HuffmanFrequency entry : frequencies) {
            if (!seen.add(entry.codePoint())) {
                throw new IllegalArgumentException(
                        "Duplicate frequency entry for " + entry.codePointLabel());
            }
            statedCounts.put(entry.codePoint(), entry.frequency());
        }
        if (!statedCounts.equals(actualCounts)) {
            throw new IllegalArgumentException(
                    "frequencies must exactly match the code points in the original message");
        }

        Map<Integer, String> codeMap = new HashMap<>();
        for (HuffmanCodeEntry entry : codes) {
            if (codeMap.put(entry.codePoint(), entry.code()) != null) {
                throw new IllegalArgumentException(
                        "Duplicate code entry for " + entry.symbolText());
            }
        }
        if (!codeMap.keySet().equals(actualCounts.keySet())) {
            throw new IllegalArgumentException(
                    "codes must cover exactly the symbols present in the message");
        }

        // Prefix-free check: no code may be a prefix of another code.
        List<String> codeValues = List.copyOf(codeMap.values());
        for (int first = 0; first < codeValues.size(); first++) {
            for (int second = first + 1; second < codeValues.size(); second++) {
                String a = codeValues.get(first);
                String b = codeValues.get(second);
                if (a.equals(b) || a.startsWith(b) || b.startsWith(a)) {
                    throw new IllegalArgumentException(
                            "Huffman codes must be unique and prefix-free");
                }
            }
        }

        StringBuilder expectedBits = new StringBuilder();
        for (int index = 0; index < message.length(); ) {
            int codePoint = message.codePointAt(index);
            expectedBits.append(codeMap.get(codePoint));
            index += Character.charCount(codePoint);
        }
        if (!expectedBits.toString().equals(encodedBits)) {
            throw new IllegalArgumentException(
                    "encodedBits do not match the stored frequency and code tables");
        }
    }
}
