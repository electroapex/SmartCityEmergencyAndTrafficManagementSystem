package com.smartcity.domain.models;

/**
 * Frequency of one character in a message, ready for Huffman tree building.
 */
public record CharacterFrequency(char symbol, int frequency) {

    public CharacterFrequency {
        if (frequency <= 0) {
            throw new IllegalArgumentException("frequency must be positive (was " + frequency + ")");
        }
    }

    /**
     * Relative probability of this symbol given the total symbol count.
     */
    public double probability(int totalFrequency) {
        if (totalFrequency <= 0) {
            throw new IllegalArgumentException("totalFrequency must be positive");
        }
        return (double) frequency / totalFrequency;
    }
}
