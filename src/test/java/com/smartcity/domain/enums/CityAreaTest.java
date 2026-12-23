package com.smartcity.domain.enums;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CityAreaTest {

    @Test
    void containsTheTwelveLahoreAreas() {
        assertEquals(12, CityArea.values().length);
        Set<String> displayNames = Arrays.stream(CityArea.values())
                .map(CityArea::displayName)
                .collect(Collectors.toSet());
        assertEquals(Set.of(
                "Gulberg", "Model Town", "DHA", "Cantt", "Johar Town", "Garden Town",
                "Faisal Town", "Township", "Iqbal Town", "Shahdara", "Wapda Town", "Anarkali"),
                displayNames);
    }

    @Test
    void usesEnumNamesAsStableIdentifiers() {
        assertEquals("GULBERG", CityArea.GULBERG.name());
        assertEquals("MODEL_TOWN", CityArea.MODEL_TOWN.name());
    }
}
