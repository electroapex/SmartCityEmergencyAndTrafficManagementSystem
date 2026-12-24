package com.smartcity.persistence.repositories;

import com.smartcity.persistence.json.AreaCatalogEntry;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.StorageLayout;

public final class JsonAreaRepository
        extends AbstractJsonRepository<AreaCatalogEntry>
        implements AreaRepository {

    public JsonAreaRepository(JsonFileStore fileStore, StorageLayout layout) {
        super(new JsonCollectionStore<>(
                fileStore,
                layout.areasFile(),
                AreaCatalogEntry.class,
                AreaCatalogEntry::id));
    }
}
