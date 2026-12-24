package com.smartcity.services;

import com.smartcity.algorithms.HuffmanTree;
import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.domain.models.HuffmanMessageRecord;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.JsonMapperFactory;
import com.smartcity.persistence.json.StorageLayout;
import com.smartcity.persistence.repositories.HuffmanMessageRepository;
import com.smartcity.persistence.repositories.JsonHuffmanMessageRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HuffmanServiceTest {

    @TempDir
    Path tempDirectory;

    private StorageLayout layout;
    private JsonFileStore store;
    private HuffmanMessageRepository repository;
    private HuffmanService service;

    @BeforeEach
    void setUp() {
        layout = new StorageLayout(tempDirectory.resolve("data"));
        store = new JsonFileStore(JsonMapperFactory.create());
        repository = new JsonHuffmanMessageRepository(store, layout);
        service = new HuffmanService(repository);
    }

    @Test
    void encodePersistsRecordAndHistoryIsNewestFirst() throws Exception {
        HuffmanMessageRecord first = service.encode("EMERGENCY HEART PATIENT NEED ICU");
        HuffmanMessageRecord second = service.encode("Unit 7 to base");

        assertEquals("MSG-001", first.messageId());
        assertEquals("MSG-002", second.messageId());
        assertTrue(first.encodedBits().chars().allMatch(bit -> bit == '0' || bit == '1'));
        assertEquals("EMERGENCY HEART PATIENT NEED ICU".getBytes(StandardCharsets.UTF_8).length,
                first.originalSizeBytes());
        assertEquals((first.encodedBits().length() + 7) / 8, first.encodedPayloadBytes());
        assertTrue(first.metadataBytes() > 0);
        assertEquals(first.encodedPayloadBytes() + first.metadataBytes(), first.totalCompressedBytes());
        assertFalse(first.frequencies().isEmpty());
        assertEquals(first.frequencies().size(), first.codes().size());

        List<HuffmanMessageRecord> history = service.history();
        assertEquals(2, history.size());
        assertEquals("MSG-002", history.get(0).messageId());
        assertEquals("MSG-001", history.get(1).messageId());
        assertEquals("MSG-002", service.latest().orElseThrow().messageId());
        assertTrue(Files.exists(layout.messagesFile()));
        String json = Files.readString(layout.messagesFile());
        assertTrue(json.contains("\"encodedBits\""));
        assertTrue(json.contains("\"frequencies\""));
        assertTrue(json.contains("\"codes\""));
        assertTrue(json.contains("\"metadataBytes\""));
    }

    @Test
    void restartRecoveryDecodesFromPersistedMetadata() throws Exception {
        String message = "ڈاکٹر 🚑 123 — EMERGENCY";
        HuffmanMessageRecord saved = service.encode(message);
        assertTrue(saved.originalSizeBytes() > message.length());

        HuffmanMessageRepository restartedRepository = new JsonHuffmanMessageRepository(store, layout);
        HuffmanService restarted = new HuffmanService(restartedRepository);
        HuffmanService.DecodeResult result = restarted.decodeStored(saved.messageId());

        assertTrue(result.matchesOriginal());
        assertEquals(message, result.decodedMessage());
        HuffmanMessageRecord restored = restarted.requireMessage(saved.messageId());
        assertEquals(saved.encodedBits(), restored.encodedBits());
        assertEquals(saved.frequencies(), restored.frequencies());
        assertEquals(saved.codes(), restored.codes());
        assertEquals(saved.metadataBytes(), restored.metadataBytes());

        HuffmanTree tree = restarted.treeFor(restored);
        assertTrue(tree.validate());
        assertEquals(tree.codeMap().size(), restored.codes().size());
        assertTrue(Files.readString(layout.messagesFile()).contains("encodedBits"));
    }

    @Test
    void previewEncodingDoesNotWriteHistory() {
        HuffmanMessageRecord preview = service.previewEncode("PREVIEW MESSAGE");

        assertEquals("PREVIEW", preview.messageId());
        assertTrue(service.history().isEmpty());
        assertTrue(service.findById("PREVIEW").isEmpty());
        assertFalse(Files.exists(layout.messagesFile()));
        HuffmanService.DecodeResult result = service.decodeRecord(preview);
        assertTrue(result.matchesOriginal());
        assertEquals("PREVIEW MESSAGE", result.decodedMessage());

        HuffmanMessageRecord saved = service.encode("REAL MESSAGE");
        assertEquals("MSG-001", saved.messageId());
        assertEquals(1, service.history().size());
    }

    @Test
    void emptyAndSingleSymbolMessagesPersistAndRoundTrip() {
        HuffmanMessageRecord empty = service.encode("");
        HuffmanMessageRecord single = service.encode("AAAAA");

        assertEquals("", empty.encodedBits());
        assertTrue(empty.frequencies().isEmpty());
        assertTrue(empty.codes().isEmpty());
        assertEquals(0, empty.originalSizeBytes());
        assertEquals(0, empty.encodedPayloadBytes());
        assertEquals(0, empty.metadataBytes());
        assertEquals(0.0, empty.payloadCompressionRatio());
        assertEquals(0.0, empty.totalCompressionRatio());
        assertEquals(0.0, empty.totalSpaceSavedPercent());
        assertEquals("", service.decodeStored(empty.messageId()).decodedMessage());
        assertTrue(service.decodeStored(empty.messageId()).matchesOriginal());
        assertTrue(service.treeFor(empty).isEmpty());

        assertEquals("00000", single.encodedBits());
        assertEquals(1, single.encodedPayloadBytes());
        assertEquals(6, single.metadataBytes());
        assertEquals(7, single.totalCompressedBytes());
        assertTrue(service.decodeStored(single.messageId()).matchesOriginal());
        assertEquals("AAAAA", service.decodeStored(single.messageId()).decodedMessage());
        HuffmanTree singleTree = service.treeFor(single);
        assertTrue(singleTree.root().isLeaf());
        assertEquals("0", singleTree.codes().get(0).code());
    }

    @Test
    void decodeOverrideSupportsValidAlternateBitsAndRejectsInvalidSequences() {
        HuffmanMessageRecord record = service.encode("AAB");
        assertEquals("110", record.encodedBits());

        HuffmanService.DecodeResult stored = service.decode(record.messageId(), "");
        assertTrue(stored.matchesOriginal());
        assertEquals("AAB", stored.decodedMessage());

        HuffmanService.DecodeResult alternate = service.decode(record.messageId(), "101");
        assertFalse(alternate.matchesOriginal());
        assertEquals("ABA", alternate.decodedMessage());

        assertThrows(IllegalArgumentException.class,
                () -> service.decode(record.messageId(), "012"));
        assertThrows(IllegalArgumentException.class,
                () -> service.decode(record.messageId(), "1"));
        assertThrows(IllegalArgumentException.class,
                () -> service.decode(record.messageId(), "1111"));
        assertThrows(EntityNotFoundException.class, () -> service.decodeStored("MSG-999"));
        assertThrows(EntityNotFoundException.class, () -> service.decode("MSG-999", "0"));
    }

    @Test
    void summaryAggregatesRealMeasurementsAcrossHistory() {
        service.encode("AAAAABBBCC");
        service.encode("");
        service.encode("EMERGENCY HEART PATIENT NEED ICU");
        HuffmanService.CompressionSummary summary = service.summary();

        List<HuffmanMessageRecord> history = service.history();
        long original = history.stream().mapToLong(HuffmanMessageRecord::originalSizeBytes).sum();
        long payload = history.stream().mapToLong(HuffmanMessageRecord::encodedPayloadBytes).sum();
        long metadata = history.stream().mapToLong(HuffmanMessageRecord::metadataBytes).sum();
        long bits = history.stream().mapToLong(HuffmanMessageRecord::encodedBitCount).sum();
        long codePoints = history.stream().mapToLong(HuffmanMessageRecord::messageCodePoints).sum();

        assertEquals(3, summary.totalMessages());
        assertEquals(1, summary.emptyMessages());
        assertEquals(original, summary.totalOriginalBytes());
        assertEquals(payload, summary.totalPayloadBytes());
        assertEquals(metadata, summary.totalMetadataBytes());
        assertEquals(payload + metadata, summary.totalStoredBytes());
        assertEquals(bits, summary.totalBits());
        assertEquals(codePoints, summary.totalCodePoints());
        assertEquals((double) original / payload, summary.aggregatePayloadRatio(), 1e-9);
        assertEquals((double) original / (payload + metadata), summary.aggregateTotalRatio(), 1e-9);
        assertEquals(100.0 * (original - payload) / original,
                summary.aggregatePayloadSpaceSavedPercent(), 1e-9);
        assertEquals(100.0 * (original - payload - metadata) / original,
                summary.aggregateTotalSpaceSavedPercent(), 1e-9);
        assertEquals((double) bits / codePoints, summary.averageBitsPerSymbol(), 1e-9);
        assertEquals(original - payload, summary.totalBytesSavedPayload());
        assertEquals(original - payload - metadata, summary.totalBytesSavedIncludingMetadata());
        assertNotNull(summary.latest());
    }

    @Test
    void emptyHistorySummaryIsSafe() {
        HuffmanService.CompressionSummary summary = service.summary();

        assertEquals(0, summary.totalMessages());
        assertEquals(0, summary.totalOriginalBytes());
        assertEquals(0.0, summary.aggregatePayloadRatio());
        assertEquals(0.0, summary.aggregateTotalRatio());
        assertNull(summary.latest());
        assertTrue(service.latest().isEmpty());
    }
}
