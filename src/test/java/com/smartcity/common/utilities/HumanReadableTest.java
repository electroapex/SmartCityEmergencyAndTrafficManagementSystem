package com.smartcity.common.utilities;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HumanReadableTest {

    @Test
    void formatsByteSizes() {
        assertEquals("512 B", HumanReadable.bytes(512));
        assertEquals("1.0 KiB", HumanReadable.bytes(1024));
        assertEquals("1.5 MiB", HumanReadable.bytes(1024L * 1024L + 512L * 1024L));
        assertEquals("unlimited", HumanReadable.bytes(-1));
    }

    @Test
    void formatsDurations() {
        assertEquals("500 ms", HumanReadable.duration(500));
        assertEquals("2s", HumanReadable.duration(2000));
        assertEquals("1m 5s", HumanReadable.duration(65_000));
        assertEquals("1h 0m 5s", HumanReadable.duration(3_605_000));
    }
}
