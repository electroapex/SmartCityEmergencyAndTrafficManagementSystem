package com.smartcity.services;

import com.smartcity.algorithms.DynamicTrafficOptimizer;
import com.smartcity.algorithms.GreedyTrafficOptimizer;
import com.smartcity.algorithms.SignalAllocation;
import com.smartcity.algorithms.TrafficOptimizationPlan;
import com.smartcity.common.exceptions.EntityNotFoundException;
import com.smartcity.common.utilities.SequentialIds;
import com.smartcity.domain.enums.TrafficPhase;
import com.smartcity.domain.models.TrafficOptimizationRecord;
import com.smartcity.domain.models.TrafficSignal;
import com.smartcity.domain.models.TrafficTiming;
import com.smartcity.persistence.repositories.TrafficOptimizationRepository;
import com.smartcity.persistence.repositories.TrafficSignalRepository;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Traffic signal registration, updates, optimization and history lookup.
 */
public final class TrafficSignalService {

    private final TrafficSignalRepository repository;
    private final TrafficOptimizationRepository optimizationRepository;
    private final GreedyTrafficOptimizer greedyOptimizer = new GreedyTrafficOptimizer();
    private final DynamicTrafficOptimizer dynamicOptimizer = new DynamicTrafficOptimizer();

    public TrafficSignalService(TrafficSignalRepository repository) {
        this(repository, null);
    }

    public TrafficSignalService(
            TrafficSignalRepository repository,
            TrafficOptimizationRepository optimizationRepository) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.optimizationRepository = optimizationRepository;
    }

    public TrafficSignal register(
            String location,
            TrafficPhase phase,
            int vehicleCount,
            long waitingTimeSeconds,
            TrafficTiming timing) {
        String id = SequentialIds.next(
                "S", repository.findAll().stream().map(TrafficSignal::signalId).toList(), 3);
        return repository.save(new TrafficSignal(
                id, location, phase, vehicleCount, waitingTimeSeconds, timing));
    }

    public List<TrafficSignal> findAll() {
        return repository.findAll();
    }

    public TrafficSignal findById(String signalId) {
        return repository.findById(signalId)
                .orElseThrow(() -> new EntityNotFoundException("Traffic signal not found: " + signalId));
    }

    public TrafficSignal updateDemand(String signalId, int vehicleCount, long waitingTimeSeconds) {
        TrafficSignal current = findById(signalId);
        return repository.update(current.withMeasurements(vehicleCount, waitingTimeSeconds));
    }

    public TrafficSignal updateTiming(String signalId, TrafficTiming timing) {
        TrafficSignal current = findById(signalId);
        return repository.update(current.withTiming(timing));
    }

    public TrafficOptimizationPlan optimizeGreedy(int cycleSeconds) {
        return optimizeGreedy(findAll(), cycleSeconds, true);
    }

    public TrafficOptimizationPlan optimizeGreedy(
            List<TrafficSignal> signals, int cycleSeconds, boolean persist) {
        TrafficOptimizationPlan plan = greedyOptimizer.optimize(signals, cycleSeconds);
        if (persist) {
            recordOptimization(plan, signals);
        }
        return plan;
    }

    public TrafficOptimizationPlan optimizeDynamic(int cycleSeconds, int timeStepSeconds) {
        return optimizeDynamic(findAll(), cycleSeconds, timeStepSeconds, true);
    }

    public TrafficOptimizationPlan optimizeDynamic(
            List<TrafficSignal> signals, int cycleSeconds, int timeStepSeconds, boolean persist) {
        TrafficOptimizationPlan plan = dynamicOptimizer.optimize(signals, cycleSeconds, timeStepSeconds);
        if (persist) {
            recordOptimization(plan, signals);
        }
        return plan;
    }

    public void applyPlan(TrafficOptimizationPlan plan) {
        Objects.requireNonNull(plan, "plan");
        for (SignalAllocation allocation : plan.allocations()) {
            TrafficSignal signal = findById(allocation.signalId());
            TrafficTiming updated = signal.timing().withBounds(
                    signal.minimumGreenSeconds(),
                    signal.maximumGreenSeconds(),
                    plan.cycleSeconds())
                    .withCurrentGreenSeconds(allocation.allocatedGreenSeconds());
            repository.update(signal
                    .withMeasurements(signal.vehicleCount(), Math.round(allocation.totalWaitingSeconds()))
                    .withTiming(updated));
        }
    }

    public List<TrafficOptimizationRecord> optimizationHistory() {
        if (optimizationRepository == null) {
            return List.of();
        }
        return optimizationRepository.findAll().stream()
                .sorted(Comparator.comparing(TrafficOptimizationRecord::computedAt).reversed())
                .toList();
    }

    public Optional<TrafficOptimizationRecord> lastOptimization() {
        List<TrafficOptimizationRecord> history = optimizationHistory();
        return history.isEmpty() ? Optional.empty() : Optional.of(history.getFirst());
    }

    public int totalVehicleDemand() {
        return findAll().stream().mapToInt(TrafficSignal::vehicleCount).sum();
    }

    public double averageWaitingTimeSeconds() {
        List<TrafficSignal> all = findAll();
        int vehicles = all.stream().mapToInt(TrafficSignal::vehicleCount).sum();
        if (vehicles == 0) {
            return 0.0;
        }
        long totalWait = all.stream().mapToLong(TrafficSignal::waitingTimeSeconds).sum();
        return (double) totalWait / vehicles;
    }

    private void recordOptimization(TrafficOptimizationPlan plan, List<TrafficSignal> signals) {
        if (optimizationRepository == null) {
            return;
        }
        String runId = SequentialIds.next(
                "OPT", optimizationRepository.findAll().stream()
                        .map(TrafficOptimizationRecord::runId).toList(), 4);
        int totalVehicles = signals.stream().mapToInt(TrafficSignal::vehicleCount).sum();
        optimizationRepository.save(new TrafficOptimizationRecord(
                runId,
                plan.method(),
                plan.cycleSeconds(),
                plan.budgetUsedSeconds(),
                plan.allocations().size(),
                totalVehicles,
                plan.baselineWaitingTimeSeconds(),
                plan.totalWaitingTimeSeconds(),
                plan.waitingTimeReductionSeconds(),
                plan.executionTimeNanos(),
                plan.constraintsSatisfied(),
                plan.timeStepSeconds(),
                Instant.now()));
    }
}
