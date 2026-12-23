package com.smartcity.domain.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmergencyStatusTest {

    @Test
    void identifiesTerminalAndActiveStates() {
        assertTrue(EmergencyStatus.PENDING.isActive());
        assertTrue(EmergencyStatus.DISPATCHED.isActive());
        assertTrue(EmergencyStatus.COMPLETED.isTerminal());
        assertTrue(EmergencyStatus.CANCELLED.isTerminal());
        assertFalse(EmergencyStatus.PENDING.isTerminal());
        assertFalse(EmergencyStatus.DISPATCHED.isTerminal());
    }
}
