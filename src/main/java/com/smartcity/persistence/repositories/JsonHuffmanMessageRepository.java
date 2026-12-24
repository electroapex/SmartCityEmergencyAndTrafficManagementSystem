package com.smartcity.persistence.repositories;

import com.smartcity.domain.models.HuffmanMessageRecord;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.StorageLayout;

public final class JsonHuffmanMessageRepository
        extends AbstractJsonRepository<HuffmanMessageRecord>
        implements HuffmanMessageRepository {

    public JsonHuffmanMessageRepository(JsonFileStore fileStore, StorageLayout layout) {
        super(new JsonCollectionStore<>(
                fileStore,
                layout.messagesFile(),
                HuffmanMessageRecord.class,
                HuffmanMessageRecord::messageId));
    }
}
