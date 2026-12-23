package com.smartcity.domain.enums;

/**
 * Phase displayed by a traffic signal.
 */
public enum TrafficPhase {
    RED,
    YELLOW,
    GREEN,
    ALL_RED;

    public boolean permitsTraffic() {
        return this == GREEN;
    }
}
