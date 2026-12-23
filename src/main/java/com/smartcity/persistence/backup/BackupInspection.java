package com.smartcity.persistence.backup;

import java.nio.file.Path;
import java.util.Objects;

/**
 * A validated backup ready to be restored.
 */
public record BackupInspection(Path location, BackupManifest manifest, boolean compressed) {

    public BackupInspection {
        location = Objects.requireNonNull(location, "location").toAbsolutePath().normalize();
        manifest = Objects.requireNonNull(manifest, "manifest");
    }

    public int fileCount() {
        return manifest.files().size();
    }

    public long totalBytes() {
        return manifest.totalBytes();
    }
}
