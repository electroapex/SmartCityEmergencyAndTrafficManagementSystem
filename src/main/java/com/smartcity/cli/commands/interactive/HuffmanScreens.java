package com.smartcity.cli.commands.interactive;

import com.smartcity.algorithms.HuffmanTree;
import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.domain.models.HuffmanCodeEntry;
import com.smartcity.domain.models.HuffmanFrequency;
import com.smartcity.domain.models.HuffmanMessageRecord;
import com.smartcity.services.HuffmanService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * Phase 10 Communication & Compression dashboard, message input, results,
 * frequency table, Huffman tree, character codes, statistics, history and
 * decode screens.
 */
public final class HuffmanScreens {

    private HuffmanScreens() {
    }

    enum EncodeOperation {
        SAVE("Encode, compress and save to history"),
        PREVIEW("Preview compression only (do not save)");

        private final String label;

        EncodeOperation(String label) {
            this.label = label;
        }

        String label() {
            return label;
        }
    }

    public static TuiScreen menu(TuiContext context) {
        TuiTheme style = ScreenSupport.style(context);
        return new MenuScreen(
                "Communication & Compression",
                () -> dashboardHeader(context, style),
                List.of(
                        MenuItem.of("Encode Message",
                                "Enter or load an emergency message and compress it with Huffman coding",
                                () -> ScreenResult.push(encodeForm(context, style))),
                        MenuItem.of("Decode Message",
                                "Decode a stored bit sequence using its persisted Huffman metadata",
                                () -> ScreenResult.push(decodeForm(context, style))),
                        MenuItem.of("View Frequency Table",
                                "Inspect symbol frequencies for the latest encoded message",
                                () -> ScreenResult.push(withLatest(context, style,
                                        "Frequency Table", record ->
                                                frequencyTableScreen(context, record, style)))),
                        MenuItem.of("View Huffman Tree",
                                "Readable tree and node table with character, frequency, children and code",
                                () -> ScreenResult.push(withLatest(context, style,
                                        "Huffman Tree", record ->
                                                treeScreen(context, record, style)))),
                        MenuItem.of("View Character Codes",
                                "Generated binary Huffman codes for the latest message",
                                () -> ScreenResult.push(withLatest(context, style,
                                        "Character Codes", record ->
                                                codesScreen(context, record, style)))),
                        MenuItem.of("Compression Statistics",
                                "Payload versus total storage ratios and space saved including metadata",
                                () -> ScreenResult.push(statisticsScreen(context, style))),
                        MenuItem.of("Message History",
                                "Browse persisted encoded messages and open their results",
                                () -> ScreenResult.push(historyTable(context, style))),
                        MenuItem.of("Return to Dashboard",
                                "Back to the main command center",
                                ScreenResult::pop)),
                (item, index) -> switch (index) {
                    case 0 -> style.green("[ENC]");
                    case 1 -> style.teal("[DEC]");
                    case 2 -> style.amber("[FRQ]");
                    case 3 -> style.violet("[TRE]");
                    case 4 -> style.accent("[CHR]");
                    case 5 -> style.lime("[STA]");
                    case 6 -> style.warningBadge("[HIS]");
                    default -> style.dim("[ ← ]");
                },
                ScreenResult::pop,
                style);
    }

    static List<String> dashboardHeader(TuiContext context, TuiTheme style) {
        HuffmanService.CompressionSummary summary = context.compression().summary();
        List<String> lines = new ArrayList<>();
        lines.add(style.accent("  ◆  COMMUNICATION & COMPRESSION — HUFFMAN CODING"));
        if (summary.totalMessages() == 0) {
            lines.add("  Messages: 0  │  No encoded messages yet");
        } else {
            lines.add("  Messages: " + summary.totalMessages()
                    + " (empty: " + summary.emptyMessages() + ")"
                    + "  │  Original: " + summary.totalOriginalBytes() + " B"
                    + "  │  Payload: " + summary.totalPayloadBytes() + " B"
                    + "  │  Metadata: " + summary.totalMetadataBytes() + " B"
                    + "  │  Total stored: " + summary.totalStoredBytes() + " B");
            lines.add("  Aggregate space saved: payload "
                    + formatPercent(summary.aggregatePayloadSpaceSavedPercent())
                    + "  │  total incl. metadata "
                    + formatPercent(summary.aggregateTotalSpaceSavedPercent())
                    + "  │  Latest: " + summary.latest().messageId());
        }
        lines.add(style.dim("  Size model: UTF-8 original bytes; payload = ceil(bits/8); "
                + "metadata = compact frequency + code table bytes"));
        lines.add("");
        return lines;
    }

    private static TuiScreen withLatest(
            TuiContext context,
            TuiTheme style,
            String title,
            Function<HuffmanMessageRecord, TuiScreen> factory) {
        HuffmanMessageRecord latest = context.compression().latest().orElse(null);
        if (latest == null) {
            return new InfoScreen(title, () -> List.of(
                    "No encoded messages yet.",
                    "",
                    "Use Encode Message to compress an emergency message with Huffman coding."),
                    ScreenResult::pop, style);
        }
        return factory.apply(latest);
    }

    // ------------------------------------------------------------------
    // Encode Message (multiline input, load stored message, operation)
    // ------------------------------------------------------------------

    public static TuiScreen encodeForm(TuiContext context, TuiTheme style) {
        List<HuffmanMessageRecord> stored = context.compression().history();
        Map<String, HuffmanMessageRecord> byId = new HashMap<>();
        List<String> loadOptions = new ArrayList<>();
        loadOptions.add("");
        for (HuffmanMessageRecord record : stored) {
            byId.put(record.messageId(), record);
            loadOptions.add(record.messageId());
        }

        List<FormField> fields = List.of(
                new ChoiceField<>("load", "Load Previous Message", true, loadOptions,
                        id -> id.isEmpty()
                                ? "No — type a new message below"
                                : id + "  " + preview(byId.get(id).originalMessage(), 42)),
                TextAreaField.optional("message", "Emergency Message"),
                new ChoiceField<>("operation", "Encoding Operation", true,
                        List.of(EncodeOperation.values()), EncodeOperation::label));

        return new FormScreen("Encode Message", fields, form -> {
            String loadId = form.text("load");
            String typed = form.text("message");
            String message;
            if (!loadId.isEmpty()) {
                HuffmanMessageRecord loaded = byId.get(loadId);
                if (!typed.isEmpty() && !typed.equals(loaded.originalMessage())) {
                    throw new IllegalArgumentException(
                            "Choose either a previous message or type a new message, not both.");
                }
                message = loaded.originalMessage();
            } else {
                message = typed;
            }
            EncodeOperation operation = form.choice("operation");
            HuffmanMessageRecord record = operation == EncodeOperation.SAVE
                    ? context.compression().encode(message)
                    : context.compression().previewEncode(message);
            return ScreenResult.replace(resultScreen(context, record, style));
        }, ScreenResult::pop, style);
    }

    // ------------------------------------------------------------------
    // Compression results
    // ------------------------------------------------------------------

    public static TuiScreen resultScreen(
            TuiContext context, HuffmanMessageRecord record, TuiTheme style) {
        boolean preview = "PREVIEW".equals(record.messageId());
        return new MenuScreen(
                preview ? "Compression Preview" : "Compression Result",
                () -> resultHeader(record, style, preview),
                List.of(
                        MenuItem.of("View Full Frequency Table",
                                "Every symbol with frequency, share and generated code",
                                () -> ScreenResult.push(frequencyTableScreen(context, record, style))),
                        MenuItem.of("View Huffman Tree",
                                "Readable tree and node table with children and codes",
                                () -> ScreenResult.push(treeScreen(context, record, style))),
                        MenuItem.of("View Character Codes",
                                "Generated binary codes and lengths for every symbol",
                                () -> ScreenResult.push(codesScreen(context, record, style))),
                        MenuItem.of("Decode This Message",
                                "Rebuild the tree from persisted metadata and decode the bit sequence",
                                () -> ScreenResult.push(decodeResultScreen(
                                        context, context.compression().decodeRecord(record), style))),
                        MenuItem.of("Encode Another Message",
                                "Enter or load another emergency message",
                                () -> ScreenResult.replace(encodeForm(context, style))),
                        MenuItem.of("Back to Previous Screen",
                                "Return to the compression dashboard or message history",
                                ScreenResult::pop)),
                (item, index) -> switch (index) {
                    case 0 -> style.amber("[FRQ]");
                    case 1 -> style.violet("[TRE]");
                    case 2 -> style.accent("[CHR]");
                    case 3 -> style.teal("[DEC]");
                    case 4 -> style.green("[ENC]");
                    default -> style.dim("[ ← ]");
                },
                ScreenResult::pop,
                style);
    }

    private static List<String> resultHeader(
            HuffmanMessageRecord record, TuiTheme style, boolean preview) {
        List<String> lines = new ArrayList<>();
        lines.add(style.accent("  ◆  HUFFMAN COMPRESSION RESULT — "
                + (preview ? "PREVIEW (not saved to history)" : record.messageId())));
        if (record.originalMessage().isEmpty()) {
            lines.add("  Original message: (empty message)");
            lines.add("  Encoded bits: (none)");
        } else {
            lines.addAll(TuiText.wrap("  Original message: \""
                    + record.originalMessage().replace("\n", "\\n") + "\"", 114));
            appendBinary(lines, record.encodedBits(), 72, 4, style);
        }
        lines.add("");
        lines.add(style.secondary("  SIZE MEASUREMENT (UTF-8 original; payload = ceil(bits/8); "
                + "metadata = compact frequency+code table)"));
        lines.add("  Original size: " + record.originalSizeBytes() + " bytes ("
                + record.messageCodePoints() + " code points)");
        lines.add("  Encoded payload: " + record.encodedBitCount() + " bits = "
                + record.encodedPayloadBytes() + " bytes");
        lines.add("  Metadata (frequency + code table): " + record.metadataBytes() + " bytes");
        lines.add("  Total stored size (payload + metadata): " + record.totalCompressedBytes() + " bytes");
        lines.add("  Compression ratio (original / compressed): payload "
                + formatRatio(record.payloadCompressionRatio(), record.originalSizeBytes(),
                        record.encodedPayloadBytes())
                + "  │  total " + formatRatio(record.totalCompressionRatio(),
                        record.originalSizeBytes(), record.totalCompressedBytes()));
        lines.add("  Space saved: payload " + formatPercent(record.payloadSpaceSavedPercent())
                + "  │  total incl. metadata " + formatPercent(record.totalSpaceSavedPercent()));
        lines.add("");
        lines.add(style.secondary("  CHARACTER FREQUENCY TABLE"));
        if (record.frequencies().isEmpty()) {
            lines.add(style.dim("    (empty message — no symbols)"));
        } else {
            int shown = Math.min(6, record.frequencies().size());
            lines.addAll(TableScreen.renderTable(frequencyColumns(record),
                    record.frequencies().subList(0, shown), 112, style));
            if (record.frequencies().size() > shown) {
                lines.add(style.dim("    … " + (record.frequencies().size() - shown)
                        + " more symbol(s) — open View Full Frequency Table."));
            }
        }
        lines.add("");
        return lines;
    }

    private static void appendBinary(
            List<String> lines, String bits, int chunkSize, int maxChunks, TuiTheme style) {
        if (bits.isEmpty()) {
            lines.add("  Encoded bits: (none)");
            return;
        }
        int chunks = (bits.length() + chunkSize - 1) / chunkSize;
        int shown = Math.min(chunks, maxChunks);
        for (int chunk = 0; chunk < shown; chunk++) {
            int from = chunk * chunkSize;
            int to = Math.min(bits.length(), from + chunkSize);
            String prefix = chunk == 0 ? "  Encoded bits: " : "                ";
            lines.add(prefix + bits.substring(from, to));
        }
        if (chunks > shown) {
            lines.add(style.dim("                … " + (chunks - shown)
                    + " more bit line(s); full sequence is stored in the message record."));
        }
    }

    // ------------------------------------------------------------------
    // Frequency table screen
    // ------------------------------------------------------------------

    private static List<TableColumn<HuffmanFrequency>> frequencyColumns(
            HuffmanMessageRecord record) {
        Map<Integer, String> codes = codeMap(record);
        int total = record.messageCodePoints();
        return List.of(
                TableColumn.of("Symbol", HuffmanFrequency::displaySymbol),
                TableColumn.of("Code Point", HuffmanFrequency::codePointLabel),
                TableColumn.of("Frequency", entry -> Integer.toString(entry.frequency())),
                TableColumn.of("Share", entry -> String.format(Locale.ROOT, "%.1f%%",
                        entry.probability(total) * 100.0)),
                TableColumn.of("Code", entry -> codes.getOrDefault(entry.codePoint(), "-")),
                TableColumn.of("UTF-8 Bytes", entry -> Integer.toString(entry.utf8Bytes())));
    }

    public static TuiScreen frequencyTableScreen(
            TuiContext context, HuffmanMessageRecord record, TuiTheme style) {
        if (record.frequencies().isEmpty()) {
            return new InfoScreen("Frequency Table", () -> List.of(
                    "Message " + record.messageId() + " is empty.",
                    "",
                    "An empty message has no symbols, frequencies or Huffman codes."),
                    ScreenResult::pop, style);
        }
        TuiTheme theme = style;
        return new TableScreen<>(
                "Frequency Table — " + record.messageId(),
                record::frequencies,
                frequencyColumns(record),
                entry -> ScreenResult.push(symbolDetail(record, entry, theme)),
                ScreenResult::pop,
                style);
    }

    private static TuiScreen symbolDetail(
            HuffmanMessageRecord record, HuffmanFrequency entry, TuiTheme style) {
        int total = record.messageCodePoints();
        String code = codeMap(record).getOrDefault(entry.codePoint(), "-");
        return new InfoScreen(
                "Symbol " + entry.displaySymbol(),
                () -> List.of(
                        "Message: " + record.messageId(),
                        "Symbol: " + entry.displaySymbol(),
                        "Code point: " + entry.codePointLabel() + " (" + entry.codePoint() + ")",
                        "UTF-8 bytes: " + entry.utf8Bytes() + "  [" + entry.utf8Hex() + "]",
                        "Frequency: " + entry.frequency(),
                        "Share: " + String.format(Locale.ROOT, "%.2f%%",
                                entry.probability(total) * 100.0),
                        "Huffman code: " + code + " (" + code.length() + " bits)"),
                ScreenResult::pop,
                style);
    }

    // ------------------------------------------------------------------
    // Character codes screen
    // ------------------------------------------------------------------

    public static TuiScreen codesScreen(
            TuiContext context, HuffmanMessageRecord record, TuiTheme style) {
        if (record.codes().isEmpty()) {
            return new InfoScreen("Character Codes", () -> List.of(
                    "Message " + record.messageId() + " is empty.",
                    "",
                    "An empty message has no generated Huffman codes."),
                    ScreenResult::pop, style);
        }
        TuiTheme theme = style;
        Map<Integer, Integer> frequencies = new HashMap<>();
        for (HuffmanFrequency frequency : record.frequencies()) {
            frequencies.put(frequency.codePoint(), frequency.frequency());
        }
        List<HuffmanCodeEntry> orderedCodes = record.codes().stream()
                .sorted(Comparator.comparingInt((HuffmanCodeEntry entry) -> entry.code().length())
                        .thenComparing(HuffmanCodeEntry::code)
                        .thenComparingInt(HuffmanCodeEntry::codePoint))
                .toList();
        return new TableScreen<>(
                "Character Codes — " + record.messageId(),
                () -> orderedCodes,
                List.of(
                        TableColumn.of("Symbol", HuffmanCodeEntry::symbolText),
                        TableColumn.of("Code Point", entry ->
                                String.format("U+%04X", entry.codePoint())),
                        TableColumn.of("Huffman Code", HuffmanCodeEntry::code),
                        TableColumn.of("Length", entry -> entry.codeLength() + " bits"),
                        TableColumn.of("Frequency", entry -> Integer.toString(
                                frequencies.getOrDefault(entry.codePoint(), 0)))),
                entry -> ScreenResult.push(new InfoScreen(
                        "Code " + entry.symbolText(),
                        () -> List.of(
                                "Message: " + record.messageId(),
                                "Symbol: " + entry.symbolText(),
                                "Code point: " + String.format("U+%04X", entry.codePoint()),
                                "Huffman code: " + entry.code(),
                                "Code length: " + entry.codeLength() + " bits",
                                "Frequency: " + frequencies.getOrDefault(entry.codePoint(), 0)),
                        ScreenResult::pop, theme)),
                ScreenResult::pop,
                style);
    }

    // ------------------------------------------------------------------
    // Huffman tree inspection
    // ------------------------------------------------------------------

    public static TuiScreen treeScreen(
            TuiContext context, HuffmanMessageRecord record, TuiTheme style) {
        return new InfoScreen(
                "Huffman Tree — " + record.messageId(),
                () -> treeLines(context, record, style),
                ScreenResult::pop,
                style);
    }

    static List<String> treeLines(
            TuiContext context, HuffmanMessageRecord record, TuiTheme style) {
        List<String> lines = new ArrayList<>();
        lines.add("Huffman tree for " + record.messageId()
                + " — " + record.uniqueSymbols() + " symbol(s), "
                + record.messageCodePoints() + " total symbol occurrence(s)");
        if (record.frequencies().isEmpty()) {
            lines.add("");
            lines.add("Empty message — no Huffman tree or codes exist.");
            return lines;
        }
        HuffmanTree tree = context.compression().treeFor(record);
        lines.add("Height: " + tree.height() + "  │  Leaves: " + tree.leafCount()
                + "  │  Root frequency: " + tree.root().frequency()
                + "  │  Validation: " + (tree.validate() ? "PASS" : "FAIL"));
        lines.add("Edges: left = 0, right = 1; a single-symbol tree uses code 0.");
        lines.add("");
        lines.add(style.secondary("TEXTUAL TREE"));
        lines.addAll(tree.formatTree());
        lines.add("");
        lines.add(style.secondary("NODE INSPECTION (character, frequency, left child, right child, code)"));
        List<TableColumn<HuffmanTree.NodeInfo>> columns = List.of(
                TableColumn.of("Node", HuffmanTree.NodeInfo::nodeId),
                TableColumn.of("Character", HuffmanTree.NodeInfo::character),
                TableColumn.of("Frequency", info -> Integer.toString(info.frequency())),
                TableColumn.of("Left Child", HuffmanTree.NodeInfo::leftChild),
                TableColumn.of("Right Child", HuffmanTree.NodeInfo::rightChild),
                TableColumn.of("Code", info -> info.code() == null ? "-" : info.code()));
        lines.addAll(TableScreen.renderTable(columns, tree.nodeInfos(), 114, style));
        lines.add("");
        lines.add(style.dim("Tree is rebuilt from the persisted frequency table; codes are verified "
                + "against the stored code table during decoding."));
        return lines;
    }

    // ------------------------------------------------------------------
    // Compression statistics
    // ------------------------------------------------------------------

    public static TuiScreen statisticsScreen(TuiContext context, TuiTheme style) {
        return new InfoScreen(
                "Compression Statistics",
                () -> statisticsLines(context, style),
                ScreenResult::pop,
                style);
    }

    static List<String> statisticsLines(TuiContext context, TuiTheme style) {
        HuffmanService.CompressionSummary summary = context.compression().summary();
        List<String> lines = new ArrayList<>();
        lines.add(style.accent("◆  COMPRESSION STATISTICS"));
        lines.add("");
        if (summary.totalMessages() == 0) {
            lines.add("No encoded messages yet. Encode a message to collect real statistics.");
        } else {
            lines.add("Stored messages: " + summary.totalMessages()
                    + "  │  Empty messages: " + summary.emptyMessages());
            lines.add("Total original size (UTF-8): " + summary.totalOriginalBytes() + " bytes");
            lines.add("Total encoded payload: " + summary.totalPayloadBytes() + " bytes");
            lines.add("Total metadata (frequency + code table): " + summary.totalMetadataBytes() + " bytes");
            lines.add("Total stored size (payload + metadata): " + summary.totalStoredBytes() + " bytes");
            lines.add("Aggregate payload ratio: "
                    + formatRatio(summary.aggregatePayloadRatio(),
                            summary.totalOriginalBytes(), summary.totalPayloadBytes()));
            lines.add("Aggregate total ratio: "
                    + formatRatio(summary.aggregateTotalRatio(),
                            summary.totalOriginalBytes(), summary.totalStoredBytes()));
            lines.add("Aggregate space saved: payload "
                    + formatPercent(summary.aggregatePayloadSpaceSavedPercent())
                    + "  │  total incl. metadata "
                    + formatPercent(summary.aggregateTotalSpaceSavedPercent()));
            lines.add("Total encoded bits: " + summary.totalBits()
                    + "  │  Total code points: " + summary.totalCodePoints()
                    + "  │  Average bits/symbol: "
                    + String.format(Locale.ROOT, "%.3f", summary.averageBitsPerSymbol()));
            lines.add("");
            HuffmanMessageRecord latest = summary.latest();
            if (latest != null) {
                lines.add(style.secondary("LATEST MESSAGE — " + latest.messageId()));
                lines.add("  Message: " + preview(latest.originalMessage(), 78));
                lines.add("  Original: " + latest.originalSizeBytes()
                        + " B  │  Payload: " + latest.encodedPayloadBytes()
                        + " B (" + latest.encodedBitCount() + " bits)"
                        + "  │  Metadata: " + latest.metadataBytes() + " B"
                        + "  │  Total: " + latest.totalCompressedBytes() + " B");
                lines.add("  Payload ratio: " + formatRatio(latest.payloadCompressionRatio(),
                        latest.originalSizeBytes(), latest.encodedPayloadBytes())
                        + "  │  Total ratio: " + formatRatio(latest.totalCompressionRatio(),
                        latest.originalSizeBytes(), latest.totalCompressedBytes()));
                lines.add("  Space saved: payload " + formatPercent(latest.payloadSpaceSavedPercent())
                        + "  │  total " + formatPercent(latest.totalSpaceSavedPercent())
                        + "  │  Unique symbols: " + latest.uniqueSymbols());
            }
        }
        lines.add("");
        lines.add(style.secondary("MEASUREMENT METHOD"));
        lines.add("  Original size = UTF-8 bytes of the emergency message.");
        lines.add("  Encoded payload = ceil(bit count / 8) bytes.");
        lines.add("  Metadata = compact \"<symbol>=<frequency>:<code>;\" table in UTF-8 bytes.");
        lines.add("  Total stored size = encoded payload + metadata.");
        lines.add("  Ratio = original / compressed (>1 smaller, <1 larger);");
        lines.add("  payload-only savings can exceed total savings once metadata is counted.");
        return lines;
    }

    // ------------------------------------------------------------------
    // Message history
    // ------------------------------------------------------------------

    public static TuiScreen historyTable(TuiContext context, TuiTheme style) {
        return new TableScreen<>(
                "Message History",
                context.compression()::history,
                List.of(
                        TableColumn.of("ID", HuffmanMessageRecord::messageId),
                        TableColumn.of("Time", record -> {
                            String stamp = TuiFormats.timestamp(record.createdAt());
                            return stamp.substring(Math.max(0, stamp.length() - 11));
                        }),
                        TableColumn.of("Message", record -> preview(record.originalMessage(), 60)),
                        TableColumn.of("Symbols", record -> Integer.toString(record.uniqueSymbols())),
                        TableColumn.of("Bits", record -> Integer.toString(record.encodedBitCount())),
                        TableColumn.of("Orig B", record -> Integer.toString(record.originalSizeBytes())),
                        TableColumn.of("Total B", record -> Integer.toString(record.totalCompressedBytes())),
                        TableColumn.of("Saved %", record -> formatPercent(record.totalSpaceSavedPercent()))),
                record -> ScreenResult.push(resultScreen(context, record, style)),
                ScreenResult::pop,
                style);
    }

    // ------------------------------------------------------------------
    // Decode message
    // ------------------------------------------------------------------

    public static TuiScreen decodeForm(TuiContext context, TuiTheme style) {
        List<HuffmanMessageRecord> stored = context.compression().history();
        if (stored.isEmpty()) {
            return new InfoScreen("Decode Message", () -> List.of(
                    "No encoded messages available to decode.",
                    "",
                    "Use Encode Message first so the frequency and code metadata are persisted."),
                    ScreenResult::pop, style);
        }
        List<FormField> fields = List.of(
                new ChoiceField<>("message", "Stored Message", true, stored,
                        record -> record.messageId() + "  "
                                + preview(record.originalMessage(), 44)),
                TextField.optional("bits", "Encoded Bits Override (blank = stored)",
                        value -> value.chars().allMatch(bit -> bit == '0' || bit == '1')
                                ? null
                                : "Only 0 and 1 are allowed"));

        return new FormScreen("Decode Message", fields, form -> {
            HuffmanMessageRecord record = form.choice("message");
            HuffmanService.DecodeResult result = context.compression().decode(
                    record.messageId(), form.text("bits"));
            return ScreenResult.replace(decodeResultScreen(context, result, style));
        }, ScreenResult::pop, style);
    }

    public static TuiScreen decodeResultScreen(
            TuiContext context, HuffmanService.DecodeResult result, TuiTheme style) {
        return new MenuScreen(
                "Decode Result",
                () -> decodeResultHeader(result, style),
                List.of(
                        MenuItem.of("Decode Another Message",
                                "Choose another stored message or test an invalid bit sequence",
                                () -> ScreenResult.replace(decodeForm(context, style))),
                        MenuItem.of("Back to Previous Screen",
                                "Return to the compression dashboard or previous screen",
                                ScreenResult::pop)),
                (item, index) -> index == 0 ? style.teal("[DEC]") : style.dim("[ ← ]"),
                ScreenResult::pop,
                style);
    }

    private static List<String> decodeResultHeader(
            HuffmanService.DecodeResult result, TuiTheme style) {
        HuffmanMessageRecord record = result.message();
        List<String> lines = new ArrayList<>();
        lines.add(style.accent("  ◆  HUFFMAN DECODE — " + record.messageId()));
        lines.addAll(TuiText.wrap("  Original message: \""
                + record.originalMessage().replace("\n", "\\n") + "\"", 114));
        appendBinary(lines, record.encodedBits(), 72, 4, style);
        lines.addAll(TuiText.wrap("  Decoded message:  \""
                + result.decodedMessage().replace("\n", "\\n") + "\"", 114));
        if (result.matchesOriginal()) {
            lines.add("  Verification Decode(Encode(message)) = message: "
                    + style.successBadge(" PASS "));
        } else {
            lines.add("  Verification: "
                    + style.warningBadge(" DECODED TEXT DIFFERS FROM STORED ORIGINAL "));
            lines.add(style.dim("  (An override bit sequence was decoded with the rebuilt tree.)"));
        }
        lines.add("  Tree source: rebuilt from persisted frequency table; stored code table verified.");
        lines.add("");
        return lines;
    }

    // ------------------------------------------------------------------
    // Formatting helpers
    // ------------------------------------------------------------------

    static Map<Integer, String> codeMap(HuffmanMessageRecord record) {
        Map<Integer, String> map = new HashMap<>();
        for (HuffmanCodeEntry entry : record.codes()) {
            map.put(entry.codePoint(), entry.code());
        }
        return map;
    }

    static String preview(String message, int maxLength) {
        if (message.isEmpty()) {
            return "(empty)";
        }
        String singleLine = message.replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t");
        if (singleLine.length() <= maxLength) {
            return singleLine;
        }
        return singleLine.substring(0, Math.max(0, maxLength - 1)) + "…";
    }

    static String formatRatio(double ratio, long original, long compressed) {
        if (original == 0 || compressed == 0) {
            return "n/a";
        }
        return String.format(Locale.ROOT, "%.3f", ratio);
    }

    static String formatPercent(double percent) {
        return String.format(Locale.ROOT, "%+.1f%%", percent);
    }
}
