package com.smartcity.domain.models;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompressionModelsTest {

    private static final List<CharacterFrequency> AAB_FREQUENCIES = List.of(
            new CharacterFrequency('a', 2),
            new CharacterFrequency('b', 1));

    @Test
    void characterFrequencyRequiresAPositiveCount() {
        CharacterFrequency frequency = new CharacterFrequency('a', 3);

        assertEquals(0.3, frequency.probability(10), 1.0e-9);
        assertThrows(IllegalArgumentException.class, () -> new CharacterFrequency('a', 0));
        assertThrows(IllegalArgumentException.class, () -> new CharacterFrequency('a', -1));
        assertThrows(IllegalArgumentException.class, () -> frequency.probability(0));
    }

    @Test
    void compressedMessageComputesRatioAndStatistics() {
        CompressedMessage message = CompressedMessage.of(
                "aab", "010", AAB_FREQUENCIES, 3, 1);

        assertEquals(3.0, message.compressionRatio(), 1.0e-9);

        CompressionStatistics statistics = message.statistics();
        assertEquals(2, statistics.uniqueSymbols());
        assertEquals(3, statistics.encodedBitCount());
        assertEquals(2, statistics.bytesSaved());
        assertEquals(200.0 / 3.0, statistics.spaceSavedPercent(), 1.0e-9);
        assertTrue(statistics.isCompressed());
    }

    @Test
    void compressedMessageRejectsInconsistentFrequencyTables() {
        assertThrows(IllegalArgumentException.class, () -> CompressedMessage.of(
                "aab", "010",
                List.of(new CharacterFrequency('a', 1), new CharacterFrequency('b', 1)), 3, 1));
        assertThrows(IllegalArgumentException.class, () -> CompressedMessage.of(
                "aab", "010",
                List.of(new CharacterFrequency('a', 2), new CharacterFrequency('a', 1)), 3, 1));
        assertThrows(IllegalArgumentException.class, () -> CompressedMessage.of(
                "aab", "010",
                List.of(new CharacterFrequency('a', 2)), 3, 1));
    }

    @Test
    void compressedMessageRejectsInvalidBitsAndSizes() {
        assertThrows(IllegalArgumentException.class, () -> CompressedMessage.of(
                "", "010", AAB_FREQUENCIES, 3, 1));
        assertThrows(IllegalArgumentException.class, () -> CompressedMessage.of(
                "aab", "", AAB_FREQUENCIES, 3, 1));
        assertThrows(IllegalArgumentException.class, () -> CompressedMessage.of(
                "aab", "012", AAB_FREQUENCIES, 3, 1));
        assertThrows(IllegalArgumentException.class, () -> CompressedMessage.of(
                "aab", "010", AAB_FREQUENCIES, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> CompressedMessage.of(
                "aab", "010", AAB_FREQUENCIES, 3, 0));
    }

    @Test
    void compressedMessageRejectsAnIncorrectRatio() {
        assertThrows(IllegalArgumentException.class, () -> new CompressedMessage(
                "aab", "010", AAB_FREQUENCIES, 3, 1, 2.0));
    }

    @Test
    void statisticsRejectsInconsistentRatio() {
        assertThrows(IllegalArgumentException.class,
                () -> new CompressionStatistics(10, 2, 1.0, 3, 8));

        CompressionStatistics equalSizes = new CompressionStatistics(10, 10, 1.0, 2, 8);
        assertEquals(0.0, equalSizes.spaceSavedPercent(), 1.0e-9);
        assertEquals(0, equalSizes.bytesSaved());
    }
}
