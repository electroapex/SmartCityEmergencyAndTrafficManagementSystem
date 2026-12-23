package com.smartcity.persistence.json;

import com.smartcity.common.exceptions.DataAccessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonFileStoreTest {

    @TempDir
    Path tempDirectory;

    private final JsonFileStore store = new JsonFileStore(JsonMapperFactory.create());

    @Test
    void missingFileReadsAsEmpty() {
        Path file = tempDirectory.resolve("missing.json");

        assertTrue(store.readList(file, String.class).isEmpty());
        assertTrue(store.read(file, Sample.class).isEmpty());
    }

    @Test
    void emptyFileReadsAsEmpty() throws IOException {
        Path file = tempDirectory.resolve("empty.json");
        Files.createFile(file);

        assertTrue(store.readList(file, String.class).isEmpty());
        assertTrue(store.read(file, Sample.class).isEmpty());
    }

    @Test
    void writesAndReadsJson() {
        Path listFile = tempDirectory.resolve("nested/list.json");
        store.writeList(listFile, List.of("alpha", "beta"));

        assertEquals(List.of("alpha", "beta"), store.readList(listFile, String.class));
        assertTrue(Files.exists(listFile));

        Path objectFile = tempDirectory.resolve("object.json");
        store.write(objectFile, new Sample("x", 7));

        assertEquals(new Sample("x", 7), store.read(objectFile, Sample.class).orElseThrow());
    }

    @Test
    void invalidJsonIsReportedAndPreserved() throws IOException {
        Path file = tempDirectory.resolve("broken.json");
        Files.writeString(file, "{ broken");

        DataAccessException exception = assertThrows(
                DataAccessException.class, () -> store.readList(file, String.class));

        assertTrue(exception.getMessage().contains("Corrupted JSON"));
        assertTrue(exception.getMessage().contains(file.getFileName().toString()));
        assertEquals("{ broken", Files.readString(file));
    }

    @Test
    void failedSerializationLeavesTheTargetUntouched() throws IOException {
        Path file = tempDirectory.resolve("data.json");
        store.writeList(file, List.of("original"));

        assertThrows(DataAccessException.class,
                () -> store.write(file, List.of(new FailingValue())));

        assertEquals(List.of("original"), store.readList(file, String.class));
        try (Stream<Path> children = Files.list(tempDirectory)) {
            assertTrue(children.noneMatch(path -> path.getFileName().toString().endsWith(".tmp")));
        }
    }

    @Test
    void writesAreCompleteAndLeaveNoTemporaryFiles() throws IOException {
        Path file = tempDirectory.resolve("data.json");
        List<String> values = IntStream.range(0, 500)
                .mapToObj(index -> "value-" + index)
                .toList();

        store.writeList(file, values);

        assertEquals(values, store.readList(file, String.class));
        try (Stream<Path> children = Files.list(tempDirectory)) {
            assertEquals(1, children.count());
        }
    }

    record Sample(String name, int value) {
    }

    public static final class FailingValue {
        public String getValue() {
            throw new IllegalStateException("serialization failure");
        }
    }
}
