package com.smartcity.bootstrap;

import com.smartcity.cli.formatters.Output;
import com.smartcity.config.ApplicationConfig;
import com.smartcity.config.ColorMode;
import com.smartcity.config.LogLevel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HuffmanCliIntegrationTest {

    @TempDir
    Path tempDirectory;

    @Test
    void encodeAndDecodeRoundTripAcrossRestart() throws Exception {
        RunResult encoded = run("communication", "encode", "EMERGENCY HEART PATIENT NEED ICU");
        assertEquals(0, encoded.exitCode(), encoded.standardError());
        assertTrue(encoded.standardOutput().contains("Huffman encoded"));
        assertTrue(encoded.standardOutput().contains("MSG-001"));
        assertTrue(encoded.standardOutput().contains("Encoded bits:"));
        assertTrue(encoded.standardOutput().contains("Original size:"));
        assertTrue(encoded.standardOutput().contains("Total stored size:"));
        assertTrue(encoded.standardOutput().contains("Payload ratio:"));
        assertTrue(Files.exists(tempDirectory.resolve("data/communication/messages.json")));

        RunResult decoded = run("communication", "decode", "MSG-001");
        assertEquals(0, decoded.exitCode(), decoded.standardError());
        assertTrue(decoded.standardOutput().contains("Huffman decoded"));
        assertTrue(decoded.standardOutput().contains("Decoded message:"));
        assertTrue(decoded.standardOutput().contains("EMERGENCY HEART PATIENT NEED ICU"));
        assertTrue(decoded.standardOutput().contains("PASS"));

        RunResult second = run("communication", "encode", "Unit 7 to base");
        assertEquals(0, second.exitCode(), second.standardError());
        assertTrue(second.standardOutput().contains("MSG-002"));
    }

    @Test
    void decodeUnknownIdAndMorseCodecFailClearly() {
        RunResult unknown = run("communication", "decode", "MSG-999");
        assertEquals(1, unknown.exitCode());
        assertTrue(unknown.standardError().contains("was not found"));

        RunResult morseEncode = run("communication", "encode", "hello", "--codec", "MORSE");
        assertEquals(3, morseEncode.exitCode());
        assertTrue(morseEncode.standardError().contains("MORSE codec is not available"));

        RunResult morseDecode = run("communication", "decode", "MSG-001", "--codec", "MORSE");
        assertEquals(3, morseDecode.exitCode());
    }

    private RunResult run(String... args) {
        ApplicationConfig config = new ApplicationConfig(
                "SmartCity Command Center", "test-version",
                tempDirectory.resolve("config.json"), false,
                tempDirectory.resolve("data"),
                tempDirectory.resolve("backups"),
                tempDirectory.resolve("logs"),
                ColorMode.NEVER, LogLevel.WARN);
        StringWriter out = new StringWriter();
        StringWriter err = new StringWriter();
        Output output = new Output(new PrintWriter(out, true), new PrintWriter(err, true), false);
        try (ApplicationBootstrap bootstrap = new ApplicationBootstrap(config, output)) {
            int code = bootstrap.run(args);
            return new RunResult(code, out.toString(), err.toString());
        }
    }

    private record RunResult(int exitCode, String standardOutput, String standardError) {
    }
}
