package com.smartcity.cli.formatters;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.util.Objects;

/**
 * Serializes command output to pretty-printed JSON. This is a presentation
 * concern only; no file access happens here.
 */
public final class JsonFormatter {

    private final ObjectMapper mapper;

    public JsonFormatter(ObjectMapper mapper) {
        this.mapper = Objects.requireNonNull(mapper, "mapper").copy()
                .enable(SerializationFeature.INDENT_OUTPUT);
    }

    public String format(Object value) {
        try {
            return mapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "Unable to serialize output as JSON: " + exception.getOriginalMessage(), exception);
        }
    }
}
