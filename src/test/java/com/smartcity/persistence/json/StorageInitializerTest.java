package com.smartcity.persistence.json;

import com.smartcity.common.exceptions.DataAccessException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StorageInitializerTest {

    @TempDir
    Path tempDirectory;

    private StorageLayout layout;
    private JsonFileStore fileStore;
    private StorageInitializer initializer;

    @BeforeEach
    void setUp() {
        layout = new StorageLayout(tempDirectory.resolve("data"));
        fileStore = new JsonFileStore(JsonMapperFactory.create());
        initializer = new StorageInitializer(layout, fileStore);
    }

    @Test
    void createsTheDefaultDirectoryTree() {
        initializer.initialize();

        for (Path directory : layout.directories()) {
            assertTrue(Files.isDirectory(directory), () -> "missing directory: " + directory);
        }
    }

    @Test
    void seedsTheAreaCatalog() {
        initializer.initialize();

        List<AreaCatalogEntry> areas = fileStore.readList(layout.areasFile(), AreaCatalogEntry.class);

        assertEquals(12, areas.size());
        assertTrue(areas.stream().anyMatch(
                area -> area.id().equals("GULBERG") && area.displayName().equals("Gulberg")));
    }

    @Test
    void initializationIsIdempotent() {
        initializer.initialize();
        initializer.initialize();

        assertEquals(12, fileStore.readList(layout.areasFile(), AreaCatalogEntry.class).size());
    }

    @Test
    void preservesACorruptedAreaCatalog() throws IOException {
        Files.createDirectories(layout.roadsDirectory());
        Files.writeString(layout.areasFile(), "{ broken");

        assertThrows(DataAccessException.class, initializer::initialize);

        assertEquals("{ broken", Files.readString(layout.areasFile()));
    }
}
