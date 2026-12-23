package com.smartcity.persistence.backup;

import com.smartcity.common.utilities.DomainValidation;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/**
 * One file recorded in a backup manifest.
 *
 * <p>The path is always relative to the data root and is rejected if it could
 * escape that root during restoration.</p>
 */
public record BackupFileEntry(String path, long sizeBytes, String sha256) {

    private static final String SHA_256_PATTERN = "[0-9a-f]{64}";

    public BackupFileEntry {
        path = normalizePath(path);
        if (sizeBytes < 0) {
            throw new IllegalArgumentException("sizeBytes must not be negative");
        }
        sha256 = DomainValidation.requireText(sha256, "sha256");
        if (!sha256.matches(SHA_256_PATTERN)) {
            throw new IllegalArgumentException("sha256 must be 64 lowercase hexadecimal characters");
        }
    }

    private static String normalizePath(String value) {
        String text = DomainValidation.requireText(value, "path").replace('\\', '/');
        for (String segment : text.split("/")) {
            if ("..".equals(segment)) {
                throw new IllegalArgumentException("path must not contain '..'");
            }
        }
        try {
            Path relative = Path.of(text).normalize();
            if (relative.isAbsolute() || relative.startsWith("..") || relative.toString().isBlank()) {
                throw new IllegalArgumentException("path must be relative and stay inside the backup");
            }
            return relative.toString().replace('\\', '/');
        } catch (InvalidPathException exception) {
            throw new IllegalArgumentException("Invalid backup path: " + value, exception);
        }
    }
}
