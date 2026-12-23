package com.smartcity.domain.enums;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EmergencyPriorityTest {

    @Test
    void exposesNumericLevels() {
        assertEquals(1, EmergencyPriority.CRITICAL.level());
        assertEquals(2, EmergencyPriority.SERIOUS.level());
        assertEquals(3, EmergencyPriority.NORMAL.level());
    }

    @Test
    void ordersByUrgencyForAMinHeap() {
        List<EmergencyPriority> priorities = new ArrayList<>(
                List.of(EmergencyPriority.NORMAL, EmergencyPriority.CRITICAL, EmergencyPriority.SERIOUS));

        priorities.sort(EmergencyPriority.BY_URGENCY);

        assertEquals(
                List.of(EmergencyPriority.CRITICAL, EmergencyPriority.SERIOUS, EmergencyPriority.NORMAL),
                priorities);
    }

    @Test
    void convertsFromNumericLevel() {
        assertEquals(EmergencyPriority.CRITICAL, EmergencyPriority.fromLevel(1));
        assertThrows(IllegalArgumentException.class, () -> EmergencyPriority.fromLevel(0));
        assertThrows(IllegalArgumentException.class, () -> EmergencyPriority.fromLevel(4));
    }

    @Test
    void comparesUrgency() {
        assertTrue(EmergencyPriority.CRITICAL.isMoreUrgentThan(EmergencyPriority.NORMAL));
        assertFalse(EmergencyPriority.NORMAL.isMoreUrgentThan(EmergencyPriority.CRITICAL));
    }

    @Test
    void includesTheNumericLevelInToString() {
        assertEquals("CRITICAL (1)", EmergencyPriority.CRITICAL.toString());
    }
}
