package com.smartcity.cli.commands.communication;

import com.smartcity.cli.commands.GroupCommand;
import com.smartcity.cli.commands.PlannedCommand;
import com.smartcity.cli.validation.NonBlankStringConverter;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

@Command(
        name = "communication",
        description = "Encode and decode dispatch messages.",
        footer = {
                "Examples:",
                "  smartcity communication encode \"Unit 7 to base\"",
                "  smartcity communication decode \".... . .-.. .-.. ---\" -c MORSE"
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
            description = "Encode a message for transmission.",
            footer = {
                    "Examples:",
                    "  smartcity communication encode \"Unit 7 to base\"",
                    "  smartcity communication encode \"Unit 7 to base\" --codec MORSE"
            })
    public static final class Encode extends PlannedCommand {

        @Parameters(index = "0", paramLabel = "MESSAGE", converter = NonBlankStringConverter.class,
                description = "Message text; quote it when it contains spaces.")
        private String message;

        @Option(names = {"-c", "--codec"}, paramLabel = "CODEC", defaultValue = "HUFFMAN",
                description = "Encoding algorithm: ${COMPLETION-CANDIDATES} (default: ${DEFAULT-VALUE}).")
        private Codec codec;
    }

    @Command(
            name = "decode",
            description = "Decode a received message.",
            footer = {
                    "Examples:",
                    "  smartcity communication decode \"...\"",
                    "  smartcity communication decode \"...\" --codec MORSE --strict"
            })
    public static final class Decode extends PlannedCommand {

        @Parameters(index = "0", paramLabel = "MESSAGE", converter = NonBlankStringConverter.class,
                description = "Encoded message text; quote it when it contains spaces.")
        private String message;

        @Option(names = {"-c", "--codec"}, paramLabel = "CODEC", defaultValue = "HUFFMAN",
                description = "Encoding algorithm: ${COMPLETION-CANDIDATES} (default: ${DEFAULT-VALUE}).")
        private Codec codec;

        @Option(names = "--strict", description = "Reject malformed input instead of skipping invalid symbols.")
        private boolean strict;
    }
}
