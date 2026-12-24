package com.smartcity.algorithms;

import com.smartcity.domain.models.HuffmanCodeEntry;
import com.smartcity.domain.models.HuffmanFrequency;
import com.smartcity.domain.models.HuffmanMessageRecord;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HuffmanCodingTest {

    private final HuffmanEncoder encoder = new HuffmanEncoder();
    private final HuffmanDecoder decoder = new HuffmanDecoder();

    private HuffmanMessageRecord recordFor(String message) {
        HuffmanEncoder.EncodingResult result = encoder.encode(message);
        return new HuffmanMessageRecord(
                "MSG-001",
                result.originalMessage(),
                result.encodedBits(),
                result.frequencies(),
                result.codes(),
                result.originalSizeBytes(),
                result.encodedPayloadBytes(),
                result.metadataBytes(),
                Instant.parse("2026-01-01T00:00:00Z"));
    }

    @Test
    void frequencyTableCountsSymbolsAndSortsByFrequencyDescending() {
        List<HuffmanFrequency> table = encoder.frequencyTable("AABBBC");

        assertEquals(3, table.size());
        assertEquals(new HuffmanFrequency('B', 3), table.get(0));
        assertEquals(new HuffmanFrequency('A', 2), table.get(1));
        assertEquals(new HuffmanFrequency('C', 1), table.get(2));
        assertEquals(1, table.get(0).utf8Bytes());
        assertEquals("U+0042", table.get(0).codePointLabel());
        assertEquals("SPACE", new HuffmanFrequency(' ', 1).displaySymbol());
        assertEquals("\\n", new HuffmanFrequency('\n', 1).displaySymbol());
        assertEquals("U+0001", new HuffmanFrequency(1, 1).displaySymbol());
    }

    @Test
    void frequencyTableHandlesWhitespacePunctuationNumbersAndUtf8CodePoints() {
        List<HuffmanFrequency> table = encoder.frequencyTable("A a,\n1");
        Map<Integer, Integer> counts = new java.util.HashMap<>();
        for (HuffmanFrequency entry : table) {
            counts.put(entry.codePoint(), entry.frequency());
        }
        assertEquals(1, counts.get((int) 'A'));
        assertEquals(1, counts.get((int) ' '));
        assertEquals(1, counts.get((int) 'a'));
        assertEquals(1, counts.get((int) ','));
        assertEquals(1, counts.get((int) '\n'));
        assertEquals(1, counts.get((int) '1'));

        String emojiMessage = "\uD83D\uDE91\uD83D\uDE91x";
        List<HuffmanFrequency> emojiTable = encoder.frequencyTable(emojiMessage);
        assertEquals(2, emojiTable.size());
        HuffmanFrequency ambulance = emojiTable.stream()
                .filter(entry -> entry.codePoint() == 0x1F691)
                .findFirst().orElseThrow();
        assertEquals(2, ambulance.frequency());
        assertEquals(4, ambulance.utf8Bytes());
        assertEquals("🚑", ambulance.displaySymbol());
        assertTrue(encoder.frequencyTable("").isEmpty());
    }

    @Test
    void buildsValidHuffmanTreeUsingCustomMinHeap() {
        String message = "EMERGENCY HEART PATIENT NEED ICU";
        HuffmanTree tree = encoder.buildTree(message);

        assertFalse(tree.isEmpty());
        assertTrue(tree.validate());
        assertEquals(message.codePointCount(0, message.length()), tree.root().frequency());
        assertEquals(encoder.frequencyTable(message).size(), tree.leafCount());
        assertTrue(tree.height() >= 2);

        List<HuffmanCodeEntry> codes = tree.codes();
        assertEquals(tree.leafCount(), codes.size());
        Set<Integer> symbols = new HashSet<>();
        Set<String> codeWords = new HashSet<>();
        for (HuffmanCodeEntry code : codes) {
            assertTrue(code.code().chars().allMatch(bit -> bit == '0' || bit == '1'));
            assertTrue(symbols.add(code.codePoint()));
            assertTrue(codeWords.add(code.code()));
        }
        // Prefix-free property.
        for (String first : codeWords) {
            for (String second : codeWords) {
                if (!first.equals(second)) {
                    assertFalse(first.startsWith(second));
                }
            }
        }
        assertEquals(tree.leafCount() * 2 - 1, tree.nodeInfos().size());
    }

    @Test
    void treeConstructionIsDeterministicForEqualFrequencies() {
        List<HuffmanFrequency> frequencies = List.of(
                new HuffmanFrequency('D', 1),
                new HuffmanFrequency('B', 1),
                new HuffmanFrequency('A', 1),
                new HuffmanFrequency('C', 1));
        HuffmanTree first = HuffmanTree.build(frequencies);
        HuffmanTree reversed = HuffmanTree.build(List.of(
                new HuffmanFrequency('A', 1),
                new HuffmanFrequency('B', 1),
                new HuffmanFrequency('C', 1),
                new HuffmanFrequency('D', 1)));

        assertEquals(first.codeMap(), reversed.codeMap());
        assertEquals(first.root().frequency(),
                first.root().left().frequency() + first.root().right().frequency());
        assertEquals(4, first.root().frequency());
        assertTrue(first.validate());
        assertThrows(IllegalArgumentException.class, () -> HuffmanTree.build(List.of(
                new HuffmanFrequency('A', 1), new HuffmanFrequency('A', 2))));
    }

    @Test
    void handlesEmptyEmptyTreeAndSingleSymbolMessages() {
        HuffmanEncoder.EncodingResult empty = encoder.encode("");
        assertEquals("", empty.encodedBits());
        assertTrue(empty.frequencies().isEmpty());
        assertTrue(empty.codes().isEmpty());
        assertTrue(empty.tree().isEmpty());
        assertEquals(0, empty.originalSizeBytes());
        assertEquals(0, empty.encodedPayloadBytes());
        assertEquals(0, empty.metadataBytes());
        assertEquals("", decoder.decode(empty.tree(), ""));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(empty.tree(), "0"));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(empty.tree(), "abc"));

        HuffmanEncoder.EncodingResult single = encoder.encode("AAAAA");
        assertEquals(List.of(new HuffmanCodeEntry('A', "0")), single.codes());
        assertEquals("00000", single.encodedBits());
        assertEquals(1, single.encodedPayloadBytes());
        assertEquals(5, single.originalSizeBytes());
        assertEquals("A=5:0;".getBytes(StandardCharsets.UTF_8).length, single.metadataBytes());
        assertTrue(single.tree().root().isLeaf());
        assertEquals("AAAAA", decoder.decode(single.tree(), "00000"));
        assertThrows(IllegalArgumentException.class,
                () -> decoder.decode(single.tree(), "001"));
        assertThrows(IllegalArgumentException.class,
                () -> decoder.decode(single.tree(), "111"));
        assertThrows(IllegalArgumentException.class,
                () -> decoder.decode(single.tree(), "0000"));

        HuffmanEncoder.EncodingResult emoji = encoder.encode("🚑🚑🚑");
        assertEquals("000", emoji.encodedBits());
        assertEquals(12, emoji.originalSizeBytes());
        assertEquals("🚑=3:0;".getBytes(StandardCharsets.UTF_8).length, emoji.metadataBytes());
        assertEquals("🚑🚑🚑", decoder.decode(emoji.tree(), emoji.encodedBits()));
    }

    @Test
    void roundTripsVariedMessagesIncludingUtf8() {
        List<String> messages = List.of(
                "EMERGENCY HEART PATIENT NEED ICU",
                "A",
                "ABABABABAB",
                "Unit 7, code: 42! @ 03:30",
                "  multiple   spaces\nand newline\ttabs  ",
                "ڈاکٹر ڈاکٹر کو فوری مدد چاہیے",
                "Café 🚑 — 東京 12345",
                "0123456789 !\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~");
        for (String message : messages) {
            HuffmanEncoder.EncodingResult result = encoder.encode(message);
            assertEquals(message, decoder.decode(result.tree(), result.encodedBits()),
                    () -> "round trip failed for: " + message);
            assertEquals(result.originalSizeBytes(),
                    message.getBytes(StandardCharsets.UTF_8).length);
            assertEquals((result.encodedBits().length() + 7) / 8, result.encodedPayloadBytes());
            assertEquals(HuffmanEncoder.metadataSizeBytes(result.frequencies(), result.codes()),
                    result.metadataBytes());
            assertEquals(HuffmanEncoder.metadataRepresentation(
                            result.frequencies(), result.codes()).getBytes(StandardCharsets.UTF_8).length,
                    result.metadataBytes());
            HuffmanMessageRecord record = recordFor(message);
            assertEquals(message, decoder.decode(record));
        }
    }

    @Test
    void decoderRejectsInvalidBitSequencesSafely() {
        HuffmanTree tree = encoder.buildTree("AABBBC");
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(tree, "012"));
        assertThrows(IllegalArgumentException.class, () -> decoder.decode(tree, ""));
        assertEquals("AABBBC", decoder.decode(tree, encoder.encode("AABBBC").encodedBits()));

        HuffmanCodeEntry multiBit = tree.codes().stream()
                .filter(entry -> entry.codeLength() > 1)
                .findFirst().orElseThrow();
        String prefix = multiBit.code().substring(0, multiBit.codeLength() - 1);
        IllegalArgumentException incomplete = assertThrows(IllegalArgumentException.class,
                () -> decoder.decode(tree, prefix));
        assertTrue(incomplete.getMessage().contains("Incomplete")
                || incomplete.getMessage().contains("count"));

        String validBits = encoder.encode("AABBBC").encodedBits();
        assertThrows(IllegalArgumentException.class,
                () -> decoder.decode(tree, validBits + "0"));
    }

    @Test
    void treeInspectionShowsCharacterFrequencyChildrenAndCode() {
        HuffmanTree tree = encoder.buildTree("ABRACADABRA");
        List<HuffmanTree.NodeInfo> nodes = tree.nodeInfos();

        assertFalse(nodes.isEmpty());
        assertEquals("N1", nodes.get(0).nodeId());
        assertFalse(nodes.get(0).leaf());
        assertNotNull(nodes.get(0).leftChild());
        assertNotNull(nodes.get(0).rightChild());
        for (HuffmanTree.NodeInfo node : nodes) {
            assertTrue(node.frequency() > 0);
            assertNotNull(node.character());
            if (node.leaf()) {
                assertEquals("-", node.leftChild());
                assertEquals("-", node.rightChild());
                assertNotNull(node.code());
                assertTrue(node.code().chars().allMatch(bit -> bit == '0' || bit == '1'));
            } else {
                assertTrue(node.leftChild().startsWith("N"));
                assertTrue(node.rightChild().startsWith("N"));
            }
        }
        String treeText = String.join("\n", tree.formatTree());
        assertTrue(treeText.contains("freq="));
        assertTrue(treeText.contains("code="));
        assertTrue(treeText.contains("[A]"));
        assertTrue(treeText.contains("├─ 0 ─"));
        assertTrue(treeText.contains("└─ 1 ─"));
        assertTrue(tree.formatTree().size() > 2);
    }

    @Test
    void measurementModelSeparatesPayloadFromMetadata() {
        HuffmanEncoder.EncodingResult result = encoder.encode("AAAAABBBCC");
        HuffmanMessageRecord record = recordFor("AAAAABBBCC");

        assertEquals(10, record.originalSizeBytes());
        assertEquals((record.encodedBitCount() + 7) / 8, record.encodedPayloadBytes());
        assertEquals(record.encodedPayloadBytes() + record.metadataBytes(),
                record.totalCompressedBytes());
        assertEquals(result.metadataBytes(), record.metadataBytes());
        assertTrue(record.payloadCompressionRatio() > 0);
        assertEquals((double) record.originalSizeBytes() / record.encodedPayloadBytes(),
                record.payloadCompressionRatio(), 1e-9);
        assertEquals((double) record.originalSizeBytes() / record.totalCompressedBytes(),
                record.totalCompressionRatio(), 1e-9);
        assertEquals(100.0 * (record.originalSizeBytes() - record.totalCompressedBytes())
                / record.originalSizeBytes(), record.totalSpaceSavedPercent(), 1e-9);
        // The metadata table is real storage, not an in-memory illusion.
        assertTrue(record.metadataBytes() > 0);
    }

    @Test
    void validatesHuffmanModelsAndRejectsTamperedRecords() {
        assertThrows(IllegalArgumentException.class, () -> new HuffmanFrequency(-1, 1));
        assertThrows(IllegalArgumentException.class, () -> new HuffmanFrequency(0xD800, 1));
        assertThrows(IllegalArgumentException.class, () -> new HuffmanFrequency('A', 0));
        assertThrows(IllegalArgumentException.class, () -> new HuffmanCodeEntry('A', "012"));
        assertThrows(IllegalArgumentException.class, () -> new HuffmanCodeEntry('A', ""));
        assertThrows(IllegalArgumentException.class, () -> new HuffmanNode(0xD800, 1));
        assertThrows(IllegalArgumentException.class, () -> new HuffmanNode('A', 0));

        HuffmanEncoder.EncodingResult result = encoder.encode("AAB");
        HuffmanMessageRecord valid = new HuffmanMessageRecord(
                "MSG-001", result.originalMessage(), result.encodedBits(),
                result.frequencies(), result.codes(), result.originalSizeBytes(),
                result.encodedPayloadBytes(), result.metadataBytes(), Instant.now());
        assertThrows(IllegalArgumentException.class, () -> new HuffmanMessageRecord(
                "MSG-002", "AAB", "10101", result.frequencies(), result.codes(),
                // wrong bits for this code table
                result.originalSizeBytes(), result.encodedPayloadBytes(),
                result.metadataBytes(), Instant.now()));
        assertThrows(IllegalArgumentException.class, () -> new HuffmanMessageRecord(
                "MSG-003", "AAB", result.encodedBits(), result.frequencies(), result.codes(),
                result.originalSizeBytes() + 1, result.encodedPayloadBytes(),
                result.metadataBytes(), Instant.now()));
        assertThrows(IllegalArgumentException.class, () -> new HuffmanMessageRecord(
                "MSG-004", "AAB", result.encodedBits(), result.frequencies(), result.codes(),
                result.originalSizeBytes(), result.encodedPayloadBytes() + 1,
                result.metadataBytes(), Instant.now()));
        assertThrows(IllegalArgumentException.class, () -> new HuffmanMessageRecord(
                "MSG-005", "", "0", List.of(), List.of(), 0, 1, 0, Instant.now()));
        assertThrows(IllegalArgumentException.class, () -> new HuffmanMessageRecord(
                "MSG-006", "", "", List.of(), List.of(), 0, 0, 1, Instant.now()));
        assertEquals("AAB", decoder.decode(valid));
    }
}
