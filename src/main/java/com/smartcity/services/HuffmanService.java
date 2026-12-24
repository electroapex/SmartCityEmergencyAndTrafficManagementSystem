package com.smartcity.services;

import com.smartcity.algorithms.HuffmanDecoder;
import com.smartcity.algorithms.HuffmanEncoder;
import com.smartcity.algorithms.HuffmanTree;
import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.common.utilities.SequentialIds;
import com.smartcity.domain.models.HuffmanFrequency;
import com.smartcity.domain.models.HuffmanMessageRecord;
import com.smartcity.persistence.repositories.HuffmanMessageRepository;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Huffman compression workflows backed by the JSON message repository.
 *
 * <p>Every saved record retains the original message, bit sequence, frequency
 * table and generated code table, so decoding rebuilds the Huffman tree from
 * persisted metadata after a restart. Preview encoding builds the same record
 * without writing it to history.</p>
 */
public final class HuffmanService {

    public record DecodeResult(
            HuffmanMessageRecord message,
            String decodedMessage,
            boolean matchesOriginal) {
    }

    public record CompressionSummary(
            int totalMessages,
            int emptyMessages,
            long totalOriginalBytes,
            long totalPayloadBytes,
            long totalMetadataBytes,
            long totalStoredBytes,
            long totalBits,
            long totalCodePoints,
            double aggregatePayloadRatio,
            double aggregateTotalRatio,
            double aggregatePayloadSpaceSavedPercent,
            double aggregateTotalSpaceSavedPercent,
            double averageBitsPerSymbol,
            HuffmanMessageRecord latest) {

        public long totalBytesSavedPayload() {
            return totalOriginalBytes - totalPayloadBytes;
        }

        public long totalBytesSavedIncludingMetadata() {
            return totalOriginalBytes - totalStoredBytes;
        }
    }

    private final HuffmanMessageRepository repository;
    private final HuffmanEncoder encoder = new HuffmanEncoder();
    private final HuffmanDecoder decoder = new HuffmanDecoder();

    public HuffmanService(HuffmanMessageRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    // ------------------------------------------------------------------
    // Encoding and decoding
    // ------------------------------------------------------------------

    public HuffmanMessageRecord encode(String message) {
        Objects.requireNonNull(message, "message");
        HuffmanEncoder.EncodingResult result = encoder.encode(message);
        String id = SequentialIds.next(
                "MSG",
                repository.findAll().stream().map(HuffmanMessageRecord::messageId).toList(),
                3);
        HuffmanMessageRecord record = new HuffmanMessageRecord(
                id,
                result.originalMessage(),
                result.encodedBits(),
                result.frequencies(),
                result.codes(),
                result.originalSizeBytes(),
                result.encodedPayloadBytes(),
                result.metadataBytes(),
                Instant.now());
        return repository.save(record);
    }

    /** Encodes without saving to history; uses the reserved identifier PREVIEW. */
    public HuffmanMessageRecord previewEncode(String message) {
        Objects.requireNonNull(message, "message");
        HuffmanEncoder.EncodingResult result = encoder.encode(message);
        return new HuffmanMessageRecord(
                "PREVIEW",
                result.originalMessage(),
                result.encodedBits(),
                result.frequencies(),
                result.codes(),
                result.originalSizeBytes(),
                result.encodedPayloadBytes(),
                result.metadataBytes(),
                Instant.now());
    }

    /** Decodes the stored bit sequence from persisted frequency/code metadata. */
    public DecodeResult decodeStored(String messageId) {
        return decodeRecord(requireMessage(messageId));
    }

    /** Decodes a record (saved or preview) by rebuilding its Huffman tree. */
    public DecodeResult decodeRecord(HuffmanMessageRecord record) {
        Objects.requireNonNull(record, "record");
        String decoded = decoder.decode(record);
        return new DecodeResult(record, decoded, decoded.equals(record.originalMessage()));
    }

    /**
     * Decodes using the tree rebuilt from a stored message's frequency table.
     * A non-blank override replaces the stored bit sequence (used to exercise
     * invalid-sequence handling); blank uses the stored sequence.
     */
    public DecodeResult decode(String messageId, String encodedBitsOverride) {
        if (encodedBitsOverride == null || encodedBitsOverride.isBlank()) {
            return decodeStored(messageId);
        }
        HuffmanMessageRecord record = requireMessage(messageId);
        HuffmanTree tree = HuffmanTree.build(record.frequencies());
        String decoded = decoder.decode(tree, encodedBitsOverride.trim());
        return new DecodeResult(record, decoded, decoded.equals(record.originalMessage()));
    }

    // ------------------------------------------------------------------
    // Queries and metadata
    // ------------------------------------------------------------------

    public Optional<HuffmanMessageRecord> findById(String messageId) {
        return repository.findById(messageId);
    }

    public HuffmanMessageRecord requireMessage(String messageId) {
        return repository.findById(messageId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Message '" + messageId + "' was not found."));
    }

    public List<HuffmanMessageRecord> history() {
        return repository.findAll().stream()
                .sorted(Comparator.comparing(HuffmanMessageRecord::createdAt).reversed()
                        .thenComparing(Comparator.comparing(HuffmanMessageRecord::messageId).reversed()))
                .toList();
    }

    public Optional<HuffmanMessageRecord> latest() {
        return history().stream().findFirst();
    }

    public List<HuffmanFrequency> frequencyTableForMessage(HuffmanMessageRecord record) {
        Objects.requireNonNull(record, "record");
        return record.frequencies();
    }

    public List<HuffmanFrequency> analyze(String message) {
        return encoder.frequencyTable(message);
    }

    public HuffmanTree treeFor(HuffmanMessageRecord record) {
        Objects.requireNonNull(record, "record");
        return HuffmanTree.build(record.frequencies());
    }

    public CompressionSummary summary() {
        List<HuffmanMessageRecord> messages = history();
        long original = 0;
        long payload = 0;
        long metadata = 0;
        long bits = 0;
        long codePoints = 0;
        int empty = 0;
        for (HuffmanMessageRecord message : messages) {
            original += message.originalSizeBytes();
            payload += message.encodedPayloadBytes();
            metadata += message.metadataBytes();
            bits += message.encodedBits().length();
            codePoints += message.messageCodePoints();
            if (message.originalMessage().isEmpty()) {
                empty++;
            }
        }
        long stored = payload + metadata;
        double payloadRatio = payload == 0 ? 0.0 : (double) original / payload;
        double totalRatio = stored == 0 ? 0.0 : (double) original / stored;
        double payloadSaved = original == 0 ? 0.0 : 100.0 * (original - payload) / original;
        double totalSaved = original == 0 ? 0.0 : 100.0 * (original - stored) / original;
        double averageBits = codePoints == 0 ? 0.0 : (double) bits / codePoints;
        return new CompressionSummary(
                messages.size(),
                empty,
                original,
                payload,
                metadata,
                stored,
                bits,
                codePoints,
                payloadRatio,
                totalRatio,
                payloadSaved,
                totalSaved,
                averageBits,
                messages.isEmpty() ? null : messages.get(0));
    }
}
