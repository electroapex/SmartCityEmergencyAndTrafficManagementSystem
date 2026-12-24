package com.smartcity.cli.commands.interactive;

import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.cli.interactive.KeyStroke;
import com.smartcity.cli.interactive.TerminalKey;
import com.smartcity.domain.models.HuffmanMessageRecord;
import com.smartcity.services.HuffmanService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HuffmanScreensTest {

    @TempDir
    Path tempDirectory;

    private final TuiTheme plain = new TuiTheme(false);
    private TuiContext context;

    @BeforeEach
    void setUp() {
        context = TuiTestContext.create(tempDirectory).context();
    }

    private HuffmanMessageRecord encode(String message) {
        return context.compression().encode(message);
    }

    @Test
    void dashboardShowsEightOptionsAndEmptyState() {
        List<String> body = HuffmanScreens.menu(context).body(118, 40);
        String rendered = String.join("\n", body);

        assertTrue(rendered.contains("COMMUNICATION & COMPRESSION — HUFFMAN CODING"));
        assertTrue(rendered.contains("Messages: 0"));
        for (String option : List.of("Encode Message", "Decode Message", "View Frequency Table",
                "View Huffman Tree", "View Character Codes", "Compression Statistics",
                "Message History", "Return to Dashboard")) {
            assertTrue(rendered.contains(option), () -> "missing option: " + option);
        }
        assertEquals(8, body.stream().filter(line -> List.of(
                        "[ENC]", "[DEC]", "[FRQ]", "[TRE]", "[CHR]", "[STA]", "[HIS]", "[ ← ]")
                .stream().anyMatch(line::contains)).count());
    }

    @Test
    void encodeFormUsesMultilineInputAndShowsResultScreen() {
        FormScreen form = (FormScreen) HuffmanScreens.encodeForm(context, plain);
        String initial = String.join("\n", form.body(118, 32));
        assertTrue(initial.contains("Load Previous Message"));
        assertTrue(initial.contains("Emergency Message"));
        assertTrue(initial.contains("Encoding Operation"));
        assertTrue(initial.contains("Encode, compress and save to history"));

        // Move to multiline field, type across a newline, then submit.
        form.handle(KeyStroke.of(TerminalKey.TAB));
        for (char character : "EMERGENCY".toCharArray()) {
            form.handle(KeyStroke.character(character));
        }
        form.handle(KeyStroke.of(TerminalKey.ENTER));
        for (char character : "HEART PATIENT".toCharArray()) {
            form.handle(KeyStroke.character(character));
        }
        String edited = String.join("\n", form.body(118, 32));
        assertTrue(edited.contains("EMERGENCY"));
        assertTrue(edited.contains("HEART PATIENT"));
        assertEquals("EMERGENCY\nHEART PATIENT", form.text("message"));
        form.handle(KeyStroke.of(TerminalKey.TAB));
        form.handle(KeyStroke.of(TerminalKey.TAB));
        ScreenResult result = form.handle(KeyStroke.of(TerminalKey.ENTER));

        ScreenResult.Replace replaced = assertInstanceOf(ScreenResult.Replace.class, result);
        String resultText = String.join("\n", replaced.screen().body(118, 50));
        assertTrue(resultText.contains("HUFFMAN COMPRESSION RESULT — MSG-001"));
        assertTrue(resultText.contains("EMERGENCY\\nHEART PATIENT"));
        assertTrue(resultText.contains("Encoded bits:"));
        assertTrue(resultText.contains("Original size:"));
        assertTrue(resultText.contains("Encoded payload:"));
        assertTrue(resultText.contains("Metadata (frequency + code table):"));
        assertTrue(resultText.contains("Total stored size (payload + metadata):"));
        assertTrue(resultText.contains("Compression ratio (original / compressed)"));
        assertTrue(resultText.contains("Space saved: payload"));
        assertTrue(resultText.contains("CHARACTER FREQUENCY TABLE"));
        assertTrue(resultText.contains("Symbol"));
        assertTrue(resultText.contains("Code Point"));
        assertTrue(resultText.contains("Frequency"));
        assertTrue(resultText.contains("View Full Frequency Table"));
        assertTrue(resultText.contains("View Huffman Tree"));
        assertTrue(resultText.contains("Decode This Message"));
        assertEquals(1, context.compression().history().size());
        assertEquals("EMERGENCY\nHEART PATIENT",
                context.compression().history().get(0).originalMessage());
    }

    @Test
    void encodeFormSupportsPreviewAndLoadingStoredMessage() {
        TuiScreen previewForm = HuffmanScreens.encodeForm(context, plain);
        previewForm.handle(KeyStroke.of(TerminalKey.TAB));
        for (char character : "PREVIEW".toCharArray()) {
            previewForm.handle(KeyStroke.character(character));
        }
        previewForm.handle(KeyStroke.of(TerminalKey.TAB));
        previewForm.handle(KeyStroke.of(TerminalKey.RIGHT));
        previewForm.handle(KeyStroke.of(TerminalKey.TAB));
        ScreenResult previewResult = previewForm.handle(KeyStroke.of(TerminalKey.ENTER));
        ScreenResult.Replace previewReplace = assertInstanceOf(ScreenResult.Replace.class, previewResult);
        String previewText = String.join("\n", previewReplace.screen().body(118, 50));
        assertTrue(previewText.contains("PREVIEW (not saved to history)"));
        assertTrue(context.compression().history().isEmpty());

        encode("STORED MESSAGE");
        TuiScreen loadForm = HuffmanScreens.encodeForm(context, plain);
        String loadBody = String.join("\n", loadForm.body(118, 32));
        assertTrue(loadBody.contains("No — type a new message below"));
        loadForm.handle(KeyStroke.of(TerminalKey.RIGHT));
        assertTrue(String.join("\n", loadForm.body(118, 32)).contains("MSG-001"));
        loadForm.handle(KeyStroke.of(TerminalKey.TAB));
        loadForm.handle(KeyStroke.of(TerminalKey.TAB));
        loadForm.handle(KeyStroke.of(TerminalKey.TAB));
        ScreenResult loadedResult = loadForm.handle(KeyStroke.of(TerminalKey.ENTER));
        ScreenResult.Replace loadedReplace = assertInstanceOf(ScreenResult.Replace.class, loadedResult);
        String loadedText = String.join("\n", loadedReplace.screen().body(118, 50));
        assertTrue(loadedText.contains("STORED MESSAGE"));
        assertEquals(2, context.compression().history().size());
    }

    @Test
    void frequencyTableAndSymbolDetailShowStoredMetadata() {
        HuffmanMessageRecord record = encode("AABBBC");
        TuiScreen screen = HuffmanScreens.frequencyTableScreen(context, record, plain);
        String rendered = String.join("\n", screen.body(118, 40));

        assertTrue(rendered.contains("FREQUENCY TABLE — MSG-001"));
        for (String column : List.of("Symbol", "Code Point", "Frequency", "Share", "Code", "UTF-8 Bytes")) {
            assertTrue(rendered.contains(column), () -> "missing frequency column: " + column);
        }
        assertTrue(rendered.contains("U+0042"));
        assertTrue(rendered.contains("50.0%"));
        assertTrue(rendered.contains("U+0041"));

        ScreenResult.Push detail = assertInstanceOf(ScreenResult.Push.class,
                screen.handle(KeyStroke.of(TerminalKey.ENTER)));
        String detailText = String.join("\n", detail.screen().body(118, 40));
        assertTrue(detailText.contains("Frequency: 3"));
        assertTrue(detailText.contains("Huffman code:"));
        assertTrue(detailText.contains("UTF-8 bytes: 1"));

        String emptyText = String.join("\n",
                HuffmanScreens.frequencyTableScreen(context, encode(""), plain).body(118, 30));
        assertTrue(emptyText.contains("is empty"));
    }

    @Test
    void treeInspectionShowsTextualTreeAndNodeTable() {
        HuffmanMessageRecord record = encode("ABRACADABRA");
        List<String> lines = HuffmanScreens.treeLines(context, record, plain);
        String rendered = String.join("\n", lines);

        assertTrue(rendered.contains("Huffman tree for MSG-001"));
        assertTrue(rendered.contains("TEXTUAL TREE"));
        assertTrue(rendered.contains("├─ 0 ─"));
        assertTrue(rendered.contains("└─ 1 ─"));
        assertTrue(rendered.contains("freq="));
        assertTrue(rendered.contains("code="));
        assertTrue(rendered.contains("NODE INSPECTION"));
        for (String column : List.of("Character", "Frequency", "Left Child", "Right Child", "Code")) {
            assertTrue(rendered.contains(column), () -> "missing tree column: " + column);
        }
        assertTrue(rendered.contains("N1"));
        assertTrue(rendered.contains("Validation: PASS"));
        assertTrue(HuffmanScreens.treeScreen(context, record, plain).body(118, 40).size() > 0);

        String single = String.join("\n",
                HuffmanScreens.treeLines(context, encode("AAAA"), plain));
        assertTrue(single.contains("[A] freq=4 code=0"));

        String empty = String.join("\n",
                HuffmanScreens.treeLines(context, encode(""), plain));
        assertTrue(empty.contains("Empty message — no Huffman tree or codes exist"));
    }

    @Test
    void characterCodesScreenListsCodesAndLengths() {
        HuffmanMessageRecord record = encode("AABBBC");
        TuiScreen screen = HuffmanScreens.codesScreen(context, record, plain);
        String rendered = String.join("\n", screen.body(118, 40));

        assertTrue(rendered.contains("CHARACTER CODES — MSG-001"));
        for (String column : List.of("Symbol", "Code Point", "Huffman Code", "Length", "Frequency")) {
            assertTrue(rendered.contains(column), () -> "missing code column: " + column);
        }
        assertTrue(rendered.contains("1 bits"));
        assertTrue(rendered.contains("2 bits"));
        ScreenResult.Push detail = assertInstanceOf(ScreenResult.Push.class,
                screen.handle(KeyStroke.of(TerminalKey.ENTER)));
        assertTrue(String.join("\n", detail.screen().body(118, 30)).contains("Huffman code:"));
    }

    @Test
    void statisticsScreenDistinguishesPayloadAndTotalStorage() {
        String empty = String.join("\n", HuffmanScreens.statisticsLines(context, plain));
        assertTrue(empty.contains("No encoded messages yet"));
        assertTrue(empty.contains("MEASUREMENT METHOD"));
        assertTrue(empty.contains("ceil(bit count / 8)"));

        encode("AAAAABBBCC");
        encode("EMERGENCY HEART PATIENT NEED ICU");
        String stats = String.join("\n", HuffmanScreens.statisticsLines(context, plain));

        assertTrue(stats.contains("Stored messages: 2"));
        assertTrue(stats.contains("Total original size (UTF-8):"));
        assertTrue(stats.contains("Total encoded payload:"));
        assertTrue(stats.contains("Total metadata (frequency + code table):"));
        assertTrue(stats.contains("Total stored size (payload + metadata):"));
        assertTrue(stats.contains("Aggregate payload ratio:"));
        assertTrue(stats.contains("Aggregate total ratio:"));
        assertTrue(stats.contains("Aggregate space saved: payload"));
        assertTrue(stats.contains("total incl. metadata"));
        assertTrue(stats.contains("LATEST MESSAGE — MSG-002"));
        assertTrue(stats.contains("payload-only savings can exceed total savings"));
    }

    @Test
    void historyTableListsMessagesAndOpensResult() {
        encode("AABBBC");
        encode("AAB");
        TuiScreen table = HuffmanScreens.historyTable(context, plain);
        String rendered = String.join("\n", table.body(118, 40));

        assertTrue(rendered.contains("MESSAGE HISTORY"));
        for (String column : List.of("ID", "Time", "Message", "Symbols", "Bits",
                "Orig B", "Total B", "Saved %")) {
            assertTrue(rendered.contains(column), () -> "missing history column: " + column);
        }
        assertTrue(rendered.contains("MSG-002"));
        assertTrue(rendered.contains("MSG-001"));
        assertTrue(rendered.contains("AAB"));
        assertTrue(rendered.contains("12-24"), "history time should not be truncated");

        ScreenResult.Push pushed = assertInstanceOf(ScreenResult.Push.class,
                table.handle(KeyStroke.of(TerminalKey.ENTER)));
        String detail = String.join("\n", pushed.screen().body(118, 50));
        assertTrue(detail.contains("HUFFMAN COMPRESSION RESULT — MSG-002"));

        String empty = String.join("\n", HuffmanScreens.historyTable(
                TuiTestContext.create(tempDirectory.resolve("empty")).context(), plain)
                .body(118, 30));
        assertTrue(empty.contains("No records found"));
    }

    @Test
    void decodeFormVerifiesRoundTripAndRejectsInvalidOverride() {
        String noMessages = String.join("\n",
                HuffmanScreens.decodeForm(context, plain).body(118, 30));
        assertTrue(noMessages.contains("No encoded messages available to decode"));

        HuffmanMessageRecord record = encode("AAB");
        TuiScreen form = HuffmanScreens.decodeForm(context, plain);
        String formText = String.join("\n", form.body(118, 30));
        assertTrue(formText.contains("Stored Message"));
        assertTrue(formText.contains("Encoded Bits Override (blank = stored)"));
        assertTrue(formText.contains("MSG-001"));

        // Submit with blank override -> stored bits decoded and verified.
        form.handle(KeyStroke.of(TerminalKey.ENTER));
        form.handle(KeyStroke.of(TerminalKey.ENTER));
        ScreenResult result = form.handle(KeyStroke.of(TerminalKey.ENTER));
        ScreenResult.Replace replaced = assertInstanceOf(ScreenResult.Replace.class, result);
        String decoded = String.join("\n", replaced.screen().body(118, 40));
        assertTrue(decoded.contains("HUFFMAN DECODE — MSG-001"));
        assertTrue(decoded.contains("Decoded message:  \"AAB\""));
        assertTrue(decoded.contains("Verification Decode(Encode(message)) = message:"));
        assertTrue(decoded.contains("PASS"));

        // Invalid characters are rejected by the field validator.
        TuiScreen invalidChars = HuffmanScreens.decodeForm(context, plain);
        invalidChars.handle(KeyStroke.of(TerminalKey.ENTER));
        invalidChars.handle(KeyStroke.character('0'));
        invalidChars.handle(KeyStroke.character('1'));
        invalidChars.handle(KeyStroke.character('2'));
        invalidChars.handle(KeyStroke.of(TerminalKey.ENTER));
        ScreenResult invalid = invalidChars.handle(KeyStroke.of(TerminalKey.ENTER));
        assertInstanceOf(ScreenResult.None.class, invalid);
        assertTrue(invalidChars.statusMessage().contains("fix the highlighted fields"));

        // A binary but invalid length is caught by the decoder and reported in status.
        TuiScreen invalidLength = HuffmanScreens.decodeForm(context, plain);
        invalidLength.handle(KeyStroke.of(TerminalKey.ENTER));
        invalidLength.handle(KeyStroke.character('1'));
        invalidLength.handle(KeyStroke.of(TerminalKey.ENTER));
        ScreenResult invalid2 = invalidLength.handle(KeyStroke.of(TerminalKey.ENTER));
        assertInstanceOf(ScreenResult.None.class, invalid2);
        assertTrue(invalidLength.statusMessage().contains("does not match")
                || invalidLength.statusMessage().contains("Decoded symbol count"));

        // Valid alternate bits decode with a mismatch warning.
        TuiScreen alternate = HuffmanScreens.decodeForm(context, plain);
        alternate.handle(KeyStroke.of(TerminalKey.ENTER));
        for (char bit : "101".toCharArray()) {
            alternate.handle(KeyStroke.character(bit));
        }
        alternate.handle(KeyStroke.of(TerminalKey.ENTER));
        ScreenResult alternateResult = alternate.handle(KeyStroke.of(TerminalKey.ENTER));
        ScreenResult.Replace alternateReplace = assertInstanceOf(ScreenResult.Replace.class, alternateResult);
        String alternateText = String.join("\n", alternateReplace.screen().body(118, 40));
        assertTrue(alternateText.contains("DECODED TEXT DIFFERS FROM STORED ORIGINAL"));
        assertTrue(alternateText.contains("ABA"));
        assertEquals(record.encodedBits(), "110");
        assertEquals("AAB", context.compression().decodeStored(record.messageId()).decodedMessage());
    }
}
