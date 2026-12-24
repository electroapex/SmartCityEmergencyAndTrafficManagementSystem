package com.smartcity.persistence;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Summary of one data export.
 */
public record ExportResult(
        Path outputFile,
        int emergencies,
        int hospitals,
        int patients,
        int roads,
        int trafficSignals,
        int ambulanceJourneys,
        int reroutingEvents,
        int huffmanMessages) {

    public ExportResult {
        outputFile = Objects.requireNonNull(outputFile, "outputFile").toAbsolutePath().normalize();
        if (emergencies < 0 || hospitals < 0 || patients < 0 || roads < 0
                || trafficSignals < 0 || ambulanceJourneys < 0 || reroutingEvents < 0
                || huffmanMessages < 0) {
            throw new IllegalArgumentException("record counts must not be negative");
        }
    }

    public int totalRecords() {
        return emergencies + hospitals + patients + roads + trafficSignals
                + ambulanceJourneys + reroutingEvents + huffmanMessages;
    }
}
