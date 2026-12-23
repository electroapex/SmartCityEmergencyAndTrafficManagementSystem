package com.smartcity.persistence.json;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcity.common.exceptions.DataAccessException;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Small, safe JSON file gateway.
 *
 * <p>Reads treat a missing or zero-byte file as absent, but never hide invalid
 * JSON: the original file is left untouched and the error names its path.
 * Writes go to a temporary file in the same directory, are flushed to disk,
 * and are then moved into place atomically where the filesystem supports it.</p>
 */
public final class JsonFileStore {

    private final ObjectMapper mapper;

    public JsonFileStore(ObjectMapper mapper) {
        this.mapper = Objects.requireNonNull(mapper, "mapper");
    }

    public <T> List<T> readList(Path file, Class<T> elementType) {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(elementType, "elementType");
        if (isAbsentOrEmpty(file)) {
            return List.of();
        }
        JavaType listType = mapper.getTypeFactory().constructCollectionType(List.class, elementType);
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            List<T> values = mapper.readValue(reader, listType);
            return values == null ? List.of() : List.copyOf(values);
        } catch (JsonProcessingException exception) {
            throw corrupted(file, exception);
        } catch (IOException exception) {
            throw unreadable(file, exception);
        }
    }

    public <T> Optional<T> read(Path file, Class<T> type) {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(type, "type");
        if (isAbsentOrEmpty(file)) {
            return Optional.empty();
        }
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return Optional.ofNullable(mapper.readValue(reader, type));
        } catch (JsonProcessingException exception) {
            throw corrupted(file, exception);
        } catch (IOException exception) {
            throw unreadable(file, exception);
        }
    }

    public <T> T fromJson(InputStream input, Class<T> type) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(type, "type");
        try {
            return mapper.readValue(input, type);
        } catch (JsonProcessingException exception) {
            throw new DataAccessException(
                    "Corrupted JSON: " + exception.getOriginalMessage(), exception);
        } catch (IOException exception) {
            throw new DataAccessException("Unable to read JSON: " + exception.getMessage(), exception);
        }
    }

    public byte[] toJsonBytes(Object value) {
        Objects.requireNonNull(value, "value");
        try {
            return mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(value);
        } catch (JsonProcessingException exception) {
            throw new DataAccessException(
                    "Unable to serialize data as JSON: " + exception.getOriginalMessage(), exception);
        }
    }

    public void write(Path file, Object value) {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(value, "value");

        Path target = file.toAbsolutePath().normalize();
        Path parent = target.getParent();
        if (parent == null) {
            throw new DataAccessException("Cannot determine the parent directory of " + target);
        }

        Path temporary = null;
        try {
            Files.createDirectories(parent);
            temporary = Files.createTempFile(parent, target.getFileName().toString() + ".", ".tmp");

            byte[] json = mapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(value);
            try (FileChannel channel = FileChannel.open(
                    temporary, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
                channel.write(ByteBuffer.wrap(json));
                channel.write(ByteBuffer.wrap(new byte[]{'\n'}));
                channel.force(true);
            }

            try {
                Files.move(temporary, target,
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
            temporary = null;
        } catch (JsonProcessingException exception) {
            throw new DataAccessException(
                    "Unable to serialize data for " + target + ": " + exception.getOriginalMessage(),
                    exception);
        } catch (IOException exception) {
            throw new DataAccessException(
                    "Unable to write JSON file " + target + ": " + exception.getMessage(), exception);
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                    // The target was never replaced; a leftover temp file is harmless.
                }
            }
        }
    }

    public void writeList(Path file, List<?> values) {
        write(file, Objects.requireNonNull(values, "values"));
    }

    private static boolean isAbsentOrEmpty(Path file) {
        if (!Files.exists(file)) {
            return true;
        }
        try {
            return Files.size(file) == 0;
        } catch (IOException exception) {
            throw unreadable(file, exception);
        }
    }

    private static DataAccessException corrupted(Path file, JsonProcessingException exception) {
        return new DataAccessException(
                "Corrupted JSON in " + file + ": " + exception.getOriginalMessage()
                        + ". The original file was left untouched for recovery.",
                exception);
    }

    private static DataAccessException unreadable(Path file, IOException exception) {
        return new DataAccessException(
                "Unable to read JSON file " + file + ": " + exception.getMessage(), exception);
    }
}
