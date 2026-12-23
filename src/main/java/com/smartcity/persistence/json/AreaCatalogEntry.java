package com.smartcity.persistence.json;

import com.smartcity.common.utilities.DomainValidation;

/**
 * Serialized form of one {@code CityArea} in {@code roads/areas.json}.
 */
public record AreaCatalogEntry(String id, String displayName) {

    public AreaCatalogEntry {
        id = DomainValidation.requireIdentifier(id, "id");
        displayName = DomainValidation.requireText(displayName, "displayName");
    }
}
