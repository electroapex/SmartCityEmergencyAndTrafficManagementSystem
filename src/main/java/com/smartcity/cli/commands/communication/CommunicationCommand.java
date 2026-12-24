package com.smartcity.cli.commands.communication;

import com.smartcity.cli.ExitCodes;
import com.smartcity.cli.commands.BaseCommand;
import com.smartcity.cli.commands.GroupCommand;
import com.smartcity.cli.formatters.Output;
import com.smartcity.cli.validation.NonBlankStringConverter;
import com.smartcity.common.exceptions.DomainRuleException;
import com.smartcity.common.exceptions.FeatureNotAvailableException;
import com.smartcity.domain.models.HuffmanMessageRecord;
import com.smartcity.services.HuffmanService;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Callable;

@Command(
        name = "communication",
        description = "Encode and decode dispatch messages with custom Huffman coding.",
        footer = {
                "Examples:",
                "  smartcity communication encode \"EMERGENCY HEART PATIENT NEED ICU\"",
                "  smartcity communication encode \"Unit 7 to base\"",
                "  smartcity communication decode MSG-001"
        },
        subcommands = {
                CommunicationCommand.Encode.class,
                CommunicationCommand.Decode.class
        })
public final class CommunicationCommand extends GroupCommand {

    public enum Codec {
        HUFFMAN,
        MORSE
    }

    @Command(
            name = "encode",
            description = "Encode and compress a message with Huffman coding and save it to history.",
            footer = {
                    "Examples:",
                    "  smartcity communication encode \"Unit 7 to base\"",
                    "  smartcity communication encode \"EMERGENCY HEART PATIENT NEED ICU\""
            })
    public static final class Encode extends BaseCommand implements Callable<Integer> {

        @Parameters(index = "0", paramLabel = "MESSAGE", converter = NonBlankStringConverter.class,
                description = "Message text; quote it when it contains spaces.")
        private String message;

        @Option(names = {"-c", "--codec"}, paramLabel = "CODEC", defaultValue = "HUFFMAN",
                description = "Encoding algorithm: ${COMPLETION-CANDIDATES} (default: ${DEFAULT-VALUE}).")
        private Codec codec;

        private final HuffmanService huffman;
        private final Output output;

        public Encode(HuffmanService huffman, Output output) {
            this.huffman = Objects.requireNonNull(huffman, "huffman");
            this.output = Objects.requireNonNull(output, "output");
        }

        @Override
        public Integer call() {
            if (codec != Codec.HUFFMAN) {
                throw new FeatureNotAvailableException(
                        "The MORSE codec is not available; use HUFFMAN.");
            }
            HuffmanMessageRecord record = huffman.encode(message);
            output.heading("Huffman encoded");
            Map<String, String> details = new LinkedHashMap<>();
            details.put("Message ID", record.messageId());
            details.put("Encoded bits", record.encodedBits());
            details.put("Original size", record.originalSizeBytes() + " bytes (UTF-8)");
            details.put("Encoded payload", record.encodedBitCount() + " bits = "
                    + record.encodedPayloadBytes() + " bytes");
            details.put("Metadata (frequency + code table)", record.metadataBytes() + " bytes");
            details.put("Total stored size", record.totalCompressedBytes() + " bytes");
            details.put("Payload ratio", String.format(Locale.ROOT, "%.3f",
                    record.payloadCompressionRatio()));
            details.put("Total ratio (incl. metadata)", String.format(Locale.ROOT, "%.3f",
                    record.totalCompressionRatio()));
            details.put("Space saved (total)", String.format(Locale.ROOT, "%.1f%%",
                    record.totalSpaceSavedPercent()));
            output.keyValues(details);
            return ExitCodes.OK;
        }
    }

    @Command(
            name = "decode",
            description = "Decode a stored Huffman message using its persisted metadata.",
            footer = {
                    "Examples:",
                    "  smartcity communication decode MSG-001",
                    "  smartcity communication decode MSG-002"
            })
    public static final class Decode extends BaseCommand implements Callable<Integer> {

        @Parameters(index = "0", paramLabel = "MESSAGE_ID", converter = NonBlankStringConverter.class,
                description = "Stored message ID, for example MSG-001.")
        private String message;

        @Option(names = {"-c", "--codec"}, paramLabel = "CODEC", defaultValue = "HUFFMAN",
                description = "Decoding algorithm: ${COMPLETION-CANDIDATES} (default: ${DEFAULT-VALUE}).")
        private Codec codec;

        @Option(names = "--strict", description = "Reject malformed input instead of skipping invalid symbols.")
        private boolean strict;

        private final HuffmanService huffman;
        private final Output output;

        public Decode(HuffmanService huffman, Output output) {
            this.huffman = Objects.requireNonNull(huffman, "huffman");
            this.output = Objects.requireNonNull(output, "output");
        }

        @Override
        public Integer call() {
            if (codec != Codec.HUFFMAN) {
                throw new FeatureNotAvailableException(
                        "The MORSE codec is not available; use HUFFMAN.");
            }
            HuffmanService.DecodeResult result;
            try {
                result = huffman.decodeStored(message);
            } catch (IllegalArgumentException exception) {
                throw new DomainRuleException("Huffman decode failed: " + exception.getMessage());
            }
            output.heading("Huffman decoded");
            Map<String, String> details = new LinkedHashMap<>();
            details.put("Message ID", result.message().messageId());
            details.put("Encoded bits", result.message().encodedBits());
            details.put("Decoded message", result.decodedMessage());
            details.put("Verification", result.matchesOriginal()
                    ? "Decode(Encode(message)) = message: PASS"
                    : "Decoded text differs from stored original");
            output.keyValues(details);
            return ExitCodes.OK;
        }
    }
}
