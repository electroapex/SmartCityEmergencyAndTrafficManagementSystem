package com.smartcity.domain.models;

import com.smartcity.common.utilities.DomainValidation;
import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;

import java.time.Instant;
import java.util.Objects;

/**
 * One emergency call received by the command center.
 *
 * <p>The record is immutable. State changes return a new instance through
 * {@link #withStatus(EmergencyStatus)} or
 * {@link #withPriority(EmergencyPriority)}.</p>
 *
 * <p>{@code arrivalSequence} is the FIFO tie-breaker for the dispatch min-heap.
 * New records receive a positive, monotonically increasing value. A value of
 * zero marks legacy data that predates the sequence field; the dispatch service
 * normalizes it on load using creation time.</p>
 */
public record EmergencyCall(
        String callId,
        String callerName,
        String contactNumber,
        String description,
        String location,
        EmergencyPriority priority,
        Instant createdAt,
        long arrivalSequence,
        EmergencyStatus status) {

    public EmergencyCall {
        callId = DomainValidation.requireIdentifier(callId, "callId");
        callerName = DomainValidation.requireText(callerName, "callerName");
        contactNumber = DomainValidation.requireContactNumber(contactNumber, "contactNumber");
        description = DomainValidation.requireText(description, "description");
        location = DomainValidation.requireText(location, "location");
        priority = Objects.requireNonNull(priority, "priority");
        createdAt = DomainValidation.requireTimestamp(createdAt, "createdAt");
        arrivalSequence = DomainValidation.requireNonNegative(arrivalSequence, "arrivalSequence");
        status = Objects.requireNonNull(status, "status");
    }

    /**
     * Legacy-compatible constructor: records created without a sequence get
     * zero and are normalized by the dispatch service on load.
     */
    public EmergencyCall(
            String callId,
            String callerName,
            String contactNumber,
            String description,
            String location,
            EmergencyPriority priority,
            Instant createdAt,
            EmergencyStatus status) {
        this(callId, callerName, contactNumber, description, location, priority, createdAt, 0, status);
    }

    public EmergencyCall withStatus(EmergencyStatus newStatus) {
        return new EmergencyCall(
                callId, callerName, contactNumber, description, location,
                priority, createdAt, arrivalSequence, newStatus);
    }

    public EmergencyCall withPriority(EmergencyPriority newPriority) {
        return new EmergencyCall(
                callId, callerName, contactNumber, description, location,
                newPriority, createdAt, arrivalSequence, status);
    }

    public EmergencyCall withArrivalSequence(long newSequence) {
        return new EmergencyCall(
                callId, callerName, contactNumber, description, location,
                priority, createdAt, newSequence, status);
    }

    public boolean isActive() {
        return status.isActive();
    }
}
