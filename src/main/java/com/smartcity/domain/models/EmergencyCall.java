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
 */
public record EmergencyCall(
        String callId,
        String callerName,
        String contactNumber,
        String description,
        String location,
        EmergencyPriority priority,
        Instant createdAt,
        EmergencyStatus status) {

    public EmergencyCall {
        callId = DomainValidation.requireIdentifier(callId, "callId");
        callerName = DomainValidation.requireText(callerName, "callerName");
        contactNumber = DomainValidation.requireContactNumber(contactNumber, "contactNumber");
        description = DomainValidation.requireText(description, "description");
        location = DomainValidation.requireText(location, "location");
        priority = Objects.requireNonNull(priority, "priority");
        createdAt = DomainValidation.requireTimestamp(createdAt, "createdAt");
        status = Objects.requireNonNull(status, "status");
    }

    public EmergencyCall withStatus(EmergencyStatus newStatus) {
        return new EmergencyCall(
                callId, callerName, contactNumber, description, location, priority, createdAt, newStatus);
    }

    public EmergencyCall withPriority(EmergencyPriority newPriority) {
        return new EmergencyCall(
                callId, callerName, contactNumber, description, location, newPriority, createdAt, status);
    }

    public boolean isActive() {
        return status.isActive();
    }
}
