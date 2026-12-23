package com.smartcity.domain.models;

/**
 * Aggregate compression metrics derived from a {@link CompressedMessage}.
 */
public record CompressionStatistics(
        int originalSizeBytes,
        int compressedSizeBytes,
        double compressionRatio,
        int uniqueSymbols,
        int encodedBitCount) {

    private static final double RATIO_TOLERANCE = 1.0e-9;

    public CompressionStatistics {
        if (originalSizeBytes <= 0) {
            throw new IllegalArgumentException("originalSizeBytes must be positive");
        }
        if (compressedSizeBytes <= 0) {
            throw new IllegalArgumentException("compressedSizeBytes must be positive");
        }
        if (!Double.isFinite(compressionRatio) || compressionRatio < 0) {
            throw new IllegalArgumentException("compressionRatio must be a non-negative finite number");
        }
        double expectedRatio = (double) originalSizeBytes / compressedSizeBytes;
        if (Math.abs(expectedRatio - compressionRatio) > RATIO_TOLERANCE) {
            throw new IllegalArgumentException(
                    "compressionRatio must equal originalSizeBytes / compressedSizeBytes");
        }
        if (uniqueSymbols < 0) {
            throw new IllegalArgumentException("uniqueSymbols must not be negative");
        }
        if (encodedBitCount < 0) {
            throw new IllegalArgumentException("encodedBitCount must not be negative");
        }
    }

    public static CompressionStatistics from(CompressedMessage message) {
        return new CompressionStatistics(
                message.originalSizeBytes(),
                message.compressedSizeBytes(),
                message.compressionRatio(),
                message.frequencies().size(),
                message.encodedBits().length());
    }

    public int bytesSaved() {
        return originalSizeBytes - compressedSizeBytes;
    }

    public double spaceSavedPercent() {
        return 100.0 * bytesSaved() / originalSizeBytes;
    }

    public boolean isCompressed() {
        return compressedSizeBytes < originalSizeBytes;
    }
}
