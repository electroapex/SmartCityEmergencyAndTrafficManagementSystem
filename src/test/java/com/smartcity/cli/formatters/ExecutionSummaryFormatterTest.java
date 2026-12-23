package com.smartcity.cli.formatters;

import com.smartcity.common.utilities.AnsiStyle;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExecutionSummaryFormatterTest {

    @Test
    void rendersFieldsAndDetails() {
        Map<String, String> details = new LinkedHashMap<>();
        details.put("Exit code", "0");
        details.put("Cache hits", "12");
        ExecutionSummary summary = new ExecutionSummary(
                "smartcity cache status", "SUCCESS", "8 ms", details);

        String rendered = new ExecutionSummaryFormatter(new AnsiStyle(false)).format(summary);

        assertTrue(rendered.contains("Execution summary"));
        assertTrue(rendered.contains("smartcity cache status"));
        assertTrue(rendered.contains("SUCCESS"));
        assertTrue(rendered.contains("8 ms"));
        assertTrue(rendered.contains("Exit code"));
        assertTrue(rendered.contains("Cache hits"));
    }

    @Test
    void rejectsABlankCommand() {
        assertThrows(IllegalArgumentException.class,
                () -> new ExecutionSummary(" ", "SUCCESS", "1 ms", Map.of()));
    }
}
