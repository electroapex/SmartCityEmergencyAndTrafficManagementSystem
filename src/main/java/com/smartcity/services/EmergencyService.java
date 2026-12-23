package com.smartcity.services;

import com.smartcity.common.exceptions.DomainRuleException;
import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.common.utilities.SequentialIds;
import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;
import com.smartcity.domain.models.EmergencyCall;
import com.smartcity.persistence.repositories.EmergencyRepository;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Emergency call lifecycle on top of the emergency repository.
 */
public final class EmergencyService {

    private final EmergencyRepository repository;

    public EmergencyService(EmergencyRepository repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    public EmergencyCall create(
            String callerName,
            String contactNumber,
            String description,
            String location,
            EmergencyPriority priority) {
        List<EmergencyCall> existing = repository.findAll();
        String id = SequentialIds.next(
                "EM", existing.stream().map(EmergencyCall::callId).toList(), 3);
        long arrivalSequence = existing.stream()
                .mapToLong(EmergencyCall::arrivalSequence)
                .max()
                .orElse(0) + 1;
        EmergencyCall call = new EmergencyCall(
                id, callerName, contactNumber, description, location,
                priority, Instant.now(), arrivalSequence, EmergencyStatus.PENDING);
        return repository.save(call);
    }

    public List<EmergencyCall> findAll() {
        return repository.findAll().stream()
                .sorted(Comparator.comparing(EmergencyCall::createdAt).reversed())
                .toList();
    }

    public List<EmergencyCall> findHistory() {
        return findAll().stream()
                .filter(call -> call.status() != EmergencyStatus.PENDING)
                .toList();
    }

    public EmergencyCall assignArrivalSequence(String callId, long sequence) {
        EmergencyCall call = require(callId);
        if (call.arrivalSequence() == sequence) {
            return call;
        }
        return repository.update(call.withArrivalSequence(sequence));
    }

    public Optional<EmergencyCall> findById(String id) {
        return repository.findById(id);
    }

    public EmergencyCall dispatch(String id) {
        EmergencyCall call = require(id);
        if (call.status().isTerminal()) {
            throw new DomainRuleException(
                    "Emergency '" + id + "' is already " + call.status() + ".");
        }
        return repository.update(call.withStatus(EmergencyStatus.DISPATCHED));
    }

    public EmergencyCall cancel(String id) {
        EmergencyCall call = require(id);
        if (call.status().isTerminal()) {
            throw new DomainRuleException(
                    "Emergency '" + id + "' is already " + call.status() + ".");
        }
        return repository.update(call.withStatus(EmergencyStatus.CANCELLED));
    }

    private EmergencyCall require(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Emergency '" + id + "' was not found."));
    }
}
