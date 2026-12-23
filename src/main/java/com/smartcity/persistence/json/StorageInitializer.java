package com.smartcity.persistence.json;

import com.smartcity.common.exceptions.DataAccessException;
import com.smartcity.domain.enums.CityArea;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Creates the storage directory tree and seeds the canonical area catalog.
 * Initialization is idempotent and never overwrites invalid data.
 */
public final class StorageInitializer {

    private final StorageLayout layout;
    private final JsonFileStore fileStore;

    public StorageInitializer(StorageLayout layout, JsonFileStore fileStore) {
        this.layout = Objects.requireNonNull(layout, "layout");
        this.fileStore = Objects.requireNonNull(fileStore, "fileStore");
    }

    public void initialize() {
        for (Path directory : layout.directories()) {
            try {
                Files.createDirectories(directory);
            } catch (IOException exception) {
                throw new DataAccessException(
                        "Unable to create storage directory " + directory + ": " + exception.getMessage(),
                        exception);
            }
        }
        initializeAreaCatalog();
    }

    public static List<AreaCatalogEntry> areaCatalog() {
        return Arrays.stream(CityArea.values())
                .map(area -> new AreaCatalogEntry(area.name(), area.displayName()))
                .toList();
    }

    private void initializeAreaCatalog() {
        Path areasFile = layout.areasFile();
        List<AreaCatalogEntry> existing = fileStore.readList(areasFile, AreaCatalogEntry.class);
        if (existing.isEmpty()) {
            fileStore.writeList(areasFile, areaCatalog());
        }
    }
}
