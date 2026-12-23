package com.smartcity.domain.models;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * A message encoded as a bit sequence, together with the symbol frequencies
 * used by the encoder.
 *
 * <p>Compression ratio is defined as {@code originalSizeBytes /
 * compressedSizeBytes}; a value greater than one means the encoded form is
 * smaller. The canonical constructor validates that the supplied frequency
 * table exactly describes the original message.</p>
 */
public record CompressedMessage(
        String originalMessage,
        String encodedBits,
        List<CharacterFrequency> frequencies,
        int originalSizeBytes,
        int compressedSizeBytes,
        double compressionRatio) {

    private static final double RATIO_TOLERANCE = 1.0e-9;

    public CompressedMessage {
        Objects.requireNonNull(originalMessage, "originalMessage");
        if (originalMessage.isEmpty()) {
            throw new IllegalArgumentException("originalMessage must not be empty");
        }
        Objects.requireNonNull(encodedBits, "encodedBits");
        if (encodedBits.isEmpty() || !encodedBits.chars().allMatch(bit -> bit == '0' || bit == '1')) {
            throw new IllegalArgumentException("encodedBits must be a non-empty binary string");
        }
        frequencies = List.copyOf(Objects.requireNonNull(frequencies, "frequencies"));
        if (frequencies.isEmpty()) {
            throw new IllegalArgumentException("frequencies must not be empty");
        }
        originalSizeBytes = requirePositive(originalSizeBytes, "originalSizeBytes");
        compressedSizeBytes = requirePositive(compressedSizeBytes, "compressedSizeBytes");
        if (!Double.isFinite(compressionRatio) || compressionRatio < 0) {
            throw new IllegalArgumentException("compressionRatio must be a non-negative finite number");
        }
        double expectedRatio = (double) originalSizeBytes / compressedSizeBytes;
        if (Math.abs(expectedRatio - compressionRatio) > RATIO_TOLERANCE) {
            throw new IllegalArgumentException(
                    "compressionRatio must equal originalSizeBytes / compressedSizeBytes");
        }
        validateFrequencies(originalMessage, frequencies);
    }

    public static CompressedMessage of(
            String originalMessage,
            String encodedBits,
            List<CharacterFrequency> frequencies,
            int originalSizeBytes,
            int compressedSizeBytes) {
        return new CompressedMessage(
                originalMessage,
                encodedBits,
                frequencies,
                originalSizeBytes,
                compressedSizeBytes,
                (double) originalSizeBytes / compressedSizeBytes);
    }

    public CompressionStatistics statistics() {
        return CompressionStatistics.from(this);
    }

    private static int requirePositive(int value, String field) {
        if (value <= 0) {
            throw new IllegalArgumentException(field + " must be greater than zero (was " + value + ")");
        }
        return value;
    }

    private static void validateFrequencies(String message, List<CharacterFrequency> frequencies) {
        Map<Character, Long> actual = message.chars()
                .mapToObj(symbol -> (char) symbol)
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

        Set<Character> seen = new HashSet<>();
        for (CharacterFrequency entry : frequencies) {
            if (!seen.add(entry.symbol())) {
                throw new IllegalArgumentException(
                        "Duplicate frequency entry for character '" + entry.symbol() + "'");
            }
            long expected = actual.getOrDefault(entry.symbol(), 0L);
            if (expected != entry.frequency()) {
                throw new IllegalArgumentException(
                        "Frequency for '" + entry.symbol() + "' is " + entry.frequency()
                                + " but the message contains " + expected);
            }
        }
        if (seen.size() != actual.size()) {
            throw new IllegalArgumentException("frequencies must cover every character in the message");
        }
    }
}
