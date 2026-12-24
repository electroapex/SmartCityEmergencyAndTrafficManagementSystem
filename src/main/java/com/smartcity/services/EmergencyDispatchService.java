package com.smartcity.services;

import com.smartcity.algorithms.EmergencyMinHeap;
import com.smartcity.common.exceptions.DomainRuleException;
import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;
import com.smartcity.domain.models.EmergencyCall;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Emergency dispatch workflow.
 *
 * <p>The persisted repository is the source of truth. The in-memory
 * {@link EmergencyMinHeap} is rebuilt from pending records on startup and kept
 * in sync after each mutation. Equal priorities are ordered by the persisted
 * arrival sequence.</p>
 */
public final class EmergencyDispatchService {

    private final EmergencyService emergencyService;
    private final EmergencyMinHeap dispatchQueue = new EmergencyMinHeap();

    public EmergencyDispatchService(EmergencyService emergencyService) {
        this.emergencyService = Objects.requireNonNull(emergencyService, "emergencyService");
        rebuildQueue();
    }

    public EmergencyCall addCall(
            String callerName,
            String contactNumber,
            String description,
            String location,
            EmergencyPriority priority) {
        EmergencyCall call = emergencyService.create(
                callerName, contactNumber, description, location, priority);
        dispatchQueue.insert(call);
        return call;
    }

    public Optional<EmergencyCall> peekNext() {
        return dispatchQueue.isEmpty()
                ? Optional.empty()
                : Optional.of(dispatchQueue.peekMin());
    }

    public EmergencyCall dispatchNext() {
        if (dispatchQueue.isEmpty()) {
            throw new DomainRuleException("No pending emergencies in the dispatch queue.");
        }
        EmergencyCall next = dispatchQueue.peekMin();
        EmergencyCall dispatched = emergencyService.dispatch(next.callId());
        dispatchQueue.extractMin();
        return dispatched;
    }

    /**
     * Dispatches a specific call by ID, removing it from the pending heap when
     * it was pending and keeping the heap synchronized.
     */
    public EmergencyCall dispatchCall(String callId) {
        EmergencyCall call = emergencyService.findById(callId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Emergency '" + callId + "' was not found."));
        if (call.status().isTerminal()) {
            throw new DomainRuleException(
                    "Emergency '" + callId + "' is already " + call.status() + ".");
        }
        if (call.status() == EmergencyStatus.PENDING && !dispatchQueue.remove(call)) {
            rebuildQueue();
        }
        return emergencyService.dispatch(callId);
    }

    public EmergencyCall cancel(String callId) {
        EmergencyCall call = emergencyService.findById(callId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Emergency '" + callId + "' was not found."));
        EmergencyCall cancelled = emergencyService.cancel(callId);
        if (call.status() == EmergencyStatus.PENDING && !dispatchQueue.remove(call)) {
            rebuildQueue();
        }
        return cancelled;
    }

    /**
     * Recreates the queue from persisted pending records. Legacy records
     * without an arrival sequence (value zero) or with duplicate sequences are
     * normalized by creation time and written back once.
     */
    public void rebuildQueue() {
        List<EmergencyCall> chronological = emergencyService.findAll().stream()
                .sorted(Comparator.comparing(EmergencyCall::createdAt)
                        .thenComparing(EmergencyCall::callId))
                .toList();

        Set<Long> seen = new HashSet<>();
        boolean normalize = false;
        for (EmergencyCall call : chronological) {
            if (call.arrivalSequence() <= 0 || !seen.add(call.arrivalSequence())) {
                normalize = true;
                break;
            }
        }
        if (normalize) {
            long sequence = 1;
            for (EmergencyCall call : chronological) {
                if (call.arrivalSequence() != sequence) {
                    emergencyService.assignArrivalSequence(call.callId(), sequence);
                }
                sequence++;
            }
        }

        dispatchQueue.clear();
        for (EmergencyCall call : emergencyService.findAll()) {
            if (call.status() == EmergencyStatus.PENDING) {
                dispatchQueue.insert(call);
            }
        }
    }

    public EmergencyOverview overview() {
        List<EmergencyCall> all = emergencyService.findAll();
        List<EmergencyCall> queued = dispatchQueue.asList();
        int dispatched = (int) all.stream()
                .filter(call -> call.status() == EmergencyStatus.DISPATCHED)
                .count();
        int critical = (int) queued.stream()
                .filter(call -> call.priority() == EmergencyPriority.CRITICAL)
                .count();
        int serious = (int) queued.stream()
                .filter(call -> call.priority() == EmergencyPriority.SERIOUS)
                .count();
        int normal = (int) queued.stream()
                .filter(call -> call.priority() == EmergencyPriority.NORMAL)
                .count();
        return new EmergencyOverview(
                all.size(),
                dispatchQueue.size(),
                dispatched,
                critical,
                serious,
                normal,
                all.stream().limit(3).toList());
    }

    public List<EmergencyCall> heapSnapshot() {
        return dispatchQueue.asList();
    }

    public int queueSize() {
        return dispatchQueue.size();
    }

    public boolean queueEmpty() {
        return dispatchQueue.isEmpty();
    }

    public List<EmergencyCall> findAll() {
        return emergencyService.findAll();
    }

    public List<EmergencyCall> history() {
        return emergencyService.findHistory();
    }

    public Optional<EmergencyCall> findById(String callId) {
        return emergencyService.findById(callId);
    }

    public record EmergencyOverview(
            int totalCalls,
            int pendingCalls,
            int dispatchedCalls,
            int criticalQueued,
            int seriousQueued,
            int normalQueued,
            List<EmergencyCall> recentCalls) {

        public EmergencyOverview {
            recentCalls = List.copyOf(recentCalls);
        }
    }
}
