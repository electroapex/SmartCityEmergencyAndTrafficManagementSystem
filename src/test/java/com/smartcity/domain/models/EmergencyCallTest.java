package com.smartcity.domain.models;

import com.smartcity.domain.enums.EmergencyPriority;
import com.smartcity.domain.enums.EmergencyStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmergencyCallTest {

    private static final Instant CREATED_AT = Instant.parse("2026-12-23T10:00:00Z");

    private static EmergencyCall call() {
        return new EmergencyCall(
                "EM-001",
                "  Ali Khan  ",
                "0300-1234567",
                " Chest pain ",
                " Main St 12 ",
                EmergencyPriority.CRITICAL,
                CREATED_AT,
                EmergencyStatus.PENDING);
    }

    @Test
    void constructsAndNormalizesAValidCall() {
        EmergencyCall call = call();

        assertEquals("Ali Khan", call.callerName());
        assertEquals("Chest pain", call.description());
        assertEquals("Main St 12", call.location());
        assertEquals(EmergencyPriority.CRITICAL, call.priority());
        assertEquals(CREATED_AT, call.createdAt());
    }

    @Test
    void rejectsMissingOrInvalidFields() {
        assertThrows(IllegalArgumentException.class, () -> new EmergencyCall(
                " ", "Ali", "03001234567", "d", "l",
                EmergencyPriority.CRITICAL, CREATED_AT, EmergencyStatus.PENDING));
        assertThrows(IllegalArgumentException.class, () -> new EmergencyCall(
                "EM-001", " ", "03001234567", "d", "l",
                EmergencyPriority.CRITICAL, CREATED_AT, EmergencyStatus.PENDING));
        assertThrows(IllegalArgumentException.class, () -> new EmergencyCall(
                "EM-001", "Ali", "123", "d", "l",
                EmergencyPriority.CRITICAL, CREATED_AT, EmergencyStatus.PENDING));
        assertThrows(NullPointerException.class, () -> new EmergencyCall(
                "EM-001", "Ali", "03001234567", "d", "l",
                null, CREATED_AT, EmergencyStatus.PENDING));
        assertThrows(NullPointerException.class, () -> new EmergencyCall(
                "EM-001", "Ali", "03001234567", "d", "l",
                EmergencyPriority.CRITICAL, null, EmergencyStatus.PENDING));
        assertThrows(NullPointerException.class, () -> new EmergencyCall(
                "EM-001", "Ali", "03001234567", "d", "l",
                EmergencyPriority.CRITICAL, CREATED_AT, null));
    }

    @Test
    void stateChangesReturnNewInstances() {
        EmergencyCall original = call();

        EmergencyCall dispatched = original.withStatus(EmergencyStatus.DISPATCHED);
        EmergencyCall escalated = original.withPriority(EmergencyPriority.SERIOUS);

        assertEquals(EmergencyStatus.PENDING, original.status());
        assertEquals(EmergencyStatus.DISPATCHED, dispatched.status());
        assertEquals(EmergencyPriority.SERIOUS, escalated.priority());
        assertNotSame(original, dispatched);
        assertNotSame(original, escalated);
    }

    @Test
    void tracksActiveState() {
        assertTrue(call().isActive());
        assertFalse(call().withStatus(EmergencyStatus.COMPLETED).isActive());
        assertFalse(call().withStatus(EmergencyStatus.CANCELLED).isActive());
    }

    @Test
    void equalityAndHashCodeUseAllComponents() {
        assertEquals(call(), call());
        assertEquals(call().hashCode(), call().hashCode());
        assertNotEquals(call(), call().withStatus(EmergencyStatus.DISPATCHED));
    }
}
