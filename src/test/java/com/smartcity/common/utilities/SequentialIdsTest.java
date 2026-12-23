package com.smartcity.common.utilities;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SequentialIdsTest {

    @Test
    void startsAtOneWhenNoIdsExist() {
        assertEquals("H-001", SequentialIds.next("H", List.of(), 3));
    }

    @Test
    void incrementsTheHighestNumericSuffix() {
        assertEquals("EM-008", SequentialIds.next(
                "EM", List.of("EM-001", "EM-007", "manual-id", "EM-x"), 3));
    }

    @Test
    void rejectsInvalidPrefixesAndWidths() {
        assertThrows(IllegalArgumentException.class,
                () -> SequentialIds.next("E M", List.of(), 3));
        assertThrows(IllegalArgumentException.class,
                () -> SequentialIds.next("EM", List.of(), 0));
    }
}
