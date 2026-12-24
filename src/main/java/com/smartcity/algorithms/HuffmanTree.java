package com.smartcity.algorithms;

import com.smartcity.domain.models.HuffmanCodeEntry;
import com.smartcity.domain.models.HuffmanFrequency;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Custom Huffman tree built from a frequency table using the hand-written
 * {@link BinaryMinHeap} (the generic min-heap extracted from the Phase 05
 * emergency heap). No Java {@code PriorityQueue} or compression library is
 * used.
 *
 * <p>For k unique symbols and n message code points: tree construction is
 * O(k log k), code generation and node inspection are O(k), encoding is O(n),
 * and decoding is O(n). Space is O(k).</p>
 */
public final class HuffmanTree {

    /** One row for textual/table tree inspection. */
    public record NodeInfo(
            String nodeId,
            boolean leaf,
            String character,
            int frequency,
            String leftChild,
            String rightChild,
            String code) {
    }

    private final HuffmanNode root;

    private HuffmanTree(HuffmanNode root) {
        this.root = root;
    }

    /**
     * Builds a deterministic Huffman tree from a frequency table. An empty
     * table produces an empty tree; one symbol produces a single leaf.
     */
    public static HuffmanTree build(List<HuffmanFrequency> frequencies) {
        Objects.requireNonNull(frequencies, "frequencies");
        if (frequencies.isEmpty()) {
            return new HuffmanTree(null);
        }
        Set<Integer> seen = new HashSet<>();
        BinaryMinHeap<HuffmanNode> heap = new BinaryMinHeap<>(Comparator
                .comparingInt(HuffmanNode::frequency)
                .thenComparingInt(HuffmanNode::minSymbol));
        for (HuffmanFrequency frequency : frequencies) {
            Objects.requireNonNull(frequency, "frequency");
            if (!seen.add(frequency.codePoint())) {
                throw new IllegalArgumentException(
                        "Duplicate frequency entry for " + frequency.codePointLabel());
            }
            heap.insert(new HuffmanNode(frequency.codePoint(), frequency.frequency()));
        }
        while (heap.size() > 1) {
            HuffmanNode left = heap.extractMin();
            HuffmanNode right = heap.extractMin();
            heap.insert(new HuffmanNode(left, right));
        }
        return new HuffmanTree(heap.extractMin());
    }

    public boolean isEmpty() {
        return root == null;
    }

    public HuffmanNode root() {
        return root;
    }

    public int leafCount() {
        return countLeaves(root);
    }

    public int height() {
        return heightOf(root);
    }

    /**
     * Generates canonical codes: left edge appends {@code 0}, right edge
     * appends {@code 1}. A single-symbol tree assigns the code {@code 0}.
     */
    public List<HuffmanCodeEntry> codes() {
        if (root == null) {
            return List.of();
        }
        Map<Integer, String> generated = new LinkedHashMap<>();
        if (root.isLeaf()) {
            generated.put(root.codePoint(), "0");
        } else {
            collectCodes(root, "", generated);
        }
        List<HuffmanCodeEntry> entries = new ArrayList<>();
        generated.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> entries.add(new HuffmanCodeEntry(entry.getKey(), entry.getValue())));
        return List.copyOf(entries);
    }

    public Map<Integer, String> codeMap() {
        Map<Integer, String> map = new LinkedHashMap<>();
        for (HuffmanCodeEntry entry : codes()) {
            map.put(entry.codePoint(), entry.code());
        }
        return map;
    }

    /** Readable ASCII tree with symbols, frequencies and generated codes. */
    public List<String> formatTree() {
        if (root == null) {
            return List.of("(empty tree — the message has no symbols)");
        }
        if (root.isLeaf()) {
            return List.of(leafLabel(root, "0"));
        }
        Map<Integer, String> codeMap = codeMap();
        List<String> lines = new ArrayList<>();
        lines.add("(root) freq=" + root.frequency());
        appendChildren(root, "", codeMap, lines);
        return List.copyOf(lines);
    }

    /** Pre-order node rows with character, frequency, children and code. */
    public List<NodeInfo> nodeInfos() {
        if (root == null) {
            return List.of();
        }
        Map<Integer, String> codeMap = codeMap();
        List<NodeInfo> rows = new ArrayList<>();
        int[] counter = {0};
        collectNodeInfos(root, "", counter, codeMap, rows);
        return List.copyOf(rows);
    }

    public boolean validate() {
        return validateNode(root) >= 0;
    }

    private static void collectCodes(
            HuffmanNode node, String prefix, Map<Integer, String> codes) {
        if (node.isLeaf()) {
            codes.put(node.codePoint(), prefix);
            return;
        }
        collectCodes(node.left(), prefix + "0", codes);
        collectCodes(node.right(), prefix + "1", codes);
    }

    private static void appendChildren(
            HuffmanNode node,
            String prefix,
            Map<Integer, String> codeMap,
            List<String> lines) {
        if (node.isLeaf()) {
            return;
        }
        lines.add(prefix + "├─ 0 ─ " + label(node.left(), codeMap));
        appendChildren(node.left(), prefix + "│      ", codeMap, lines);
        lines.add(prefix + "└─ 1 ─ " + label(node.right(), codeMap));
        appendChildren(node.right(), prefix + "       ", codeMap, lines);
    }

    private static String leafLabel(HuffmanNode node, String code) {
        return "[" + node.displaySymbol() + "] freq=" + node.frequency()
                + " code=" + code;
    }

    private static String label(HuffmanNode node, Map<Integer, String> codeMap) {
        if (node.isLeaf()) {
            return leafLabel(node, codeMap.get(node.codePoint()));
        }
        return "(freq=" + node.frequency() + ")";
    }

    private static void collectNodeInfos(
            HuffmanNode node,
            String code,
            int[] counter,
            Map<Integer, String> codeMap,
            List<NodeInfo> rows) {
        String id = "N" + (++counter[0]);
        String leftId = "-";
        String rightId = "-";
        // Children are assigned IDs in pre-order; compute their IDs separately below.
        if (node.isLeaf()) {
            rows.add(new NodeInfo(id, true, node.displaySymbol(), node.frequency(),
                    leftId, rightId, codeMap.get(node.codePoint())));
            return;
        }
        rows.add(new NodeInfo(id, false, "•", node.frequency(),
                "", "", code.isEmpty() ? "-" : code));
        int currentIndex = rows.size() - 1;
        int leftStart = rows.size();
        collectNodeInfos(node.left(), code + "0", counter, codeMap, rows);
        int rightStart = rows.size();
        collectNodeInfos(node.right(), code + "1", counter, codeMap, rows);
        NodeInfo updated = new NodeInfo(id, false, "•", node.frequency(),
                "N" + (leftStart + 1), "N" + (rightStart + 1), code.isEmpty() ? "-" : code);
        rows.set(currentIndex, updated);
    }

    private static int countLeaves(HuffmanNode node) {
        if (node == null) {
            return 0;
        }
        if (node.isLeaf()) {
            return 1;
        }
        return countLeaves(node.left()) + countLeaves(node.right());
    }

    private static int heightOf(HuffmanNode node) {
        if (node == null) {
            return 0;
        }
        if (node.isLeaf()) {
            return 1;
        }
        return 1 + Math.max(heightOf(node.left()), heightOf(node.right()));
    }

    private static int validateNode(HuffmanNode node) {
        if (node == null) {
            return -1;
        }
        if (node.isLeaf()) {
            return node.left() == null && node.right() == null && node.frequency() > 0
                    ? 0 : -1;
        }
        if (node.left() == null || node.right() == null) {
            return -1;
        }
        int leftHeight = validateNode(node.left());
        int rightHeight = validateNode(node.right());
        if (leftHeight < 0 || rightHeight < 0) {
            return -1;
        }
        if (node.frequency() != node.left().frequency() + node.right().frequency()) {
            return -1;
        }
        return 1 + Math.max(leftHeight, rightHeight);
    }
}
