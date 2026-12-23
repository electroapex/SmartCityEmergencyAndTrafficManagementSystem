package com.smartcity.persistence.json;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

/**
 * Builds the one Jackson configuration used by configuration loading and
 * persistence. Domain models use {@code java.time.Instant}, so the Java time
 * module is registered and dates are written as ISO-8601 strings.
 *
 * <p>{@code isX()} getter detection is disabled so derived accessors such as
 * {@code isActive()} or {@code isCritical()} on domain records are not
 * serialized as extra properties. Record components are still detected by
 * Jackson's record support.</p>
 */
public final class JsonMapperFactory {

    private JsonMapperFactory() {
    }

    public static ObjectMapper create() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        mapper.setVisibility(PropertyAccessor.IS_GETTER, JsonAutoDetect.Visibility.NONE);
        return mapper;
    }
}
