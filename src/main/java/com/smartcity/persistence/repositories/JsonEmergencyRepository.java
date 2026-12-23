package com.smartcity.persistence.repositories;

import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;
import com.smartcity.domain.models.EmergencyCall;
import com.smartcity.persistence.json.JsonFileStore;
import com.smartcity.persistence.json.StorageLayout;

import java.util.List;
import java.util.Objects;

public final class JsonEmergencyRepository
        extends AbstractJsonRepository<EmergencyCall>
        implements EmergencyRepository {

    public JsonEmergencyRepository(JsonFileStore fileStore, StorageLayout layout) {
        super(new JsonCollectionStore<>(
                fileStore,
                layout.emergencyCallsFile(),
                EmergencyCall.class,
                EmergencyCall::callId));
    }

    @Override
    public List<EmergencyCall> findByStatus(EmergencyStatus status) {
        Objects.requireNonNull(status, "status");
        return findAllMatching(call -> call.status() == status);
    }

    @Override
    public List<EmergencyCall> findByPriority(EmergencyPriority priority) {
        Objects.requireNonNull(priority, "priority");
        return findAllMatching(call -> call.priority() == priority);
    }
}
