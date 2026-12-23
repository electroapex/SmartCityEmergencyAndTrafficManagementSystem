package com.smartcity.domain.enums;

/**
 * The twelve Lahore areas supported by SmartCity.
 *
 * <p>The enum constant is the stable identifier used in commands, storage and
 * algorithms. {@link #displayName()} is presentation text only and must never
 * be used as a key.</p>
 */
public enum CityArea {
    GULBERG("Gulberg"),
    MODEL_TOWN("Model Town"),
    DHA("DHA"),
    CANTT("Cantt"),
    JOHAR_TOWN("Johar Town"),
    GARDEN_TOWN("Garden Town"),
    FAISAL_TOWN("Faisal Town"),
    TOWNSHIP("Township"),
    IQBAL_TOWN("Iqbal Town"),
    SHAHDARA("Shahdara"),
    WAPDA_TOWN("Wapda Town"),
    ANARKALI("Anarkali");

    private final String displayName;

    CityArea(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
