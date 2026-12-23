package com.smartcity.services;

import com.smartcity.config.ApplicationConfig;
import com.smartcity.domain.models.SystemSnapshot;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryUsage;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;

/**
 * Collects a point-in-time view of the application and its runtime
 * environment. This is a read-only service with no CLI or persistence
 * dependencies.
 */
public final class SystemInfoService {

    private final ApplicationConfig config;

    public SystemInfoService(ApplicationConfig config) {
        this.config = Objects.requireNonNull(config, "config");
    }

    public SystemSnapshot snapshot() {
        Runtime runtime = Runtime.getRuntime();
        MemoryUsage heap = ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        MemoryUsage nonHeap = ManagementFactory.getMemoryMXBean().getNonHeapMemoryUsage();

        SystemSnapshot.OperatingSystemInfo operatingSystem = new SystemSnapshot.OperatingSystemInfo(
                System.getProperty("os.name", "unknown"),
                System.getProperty("os.version", "unknown"),
                System.getProperty("os.arch", "unknown"),
                runtime.availableProcessors());

        SystemSnapshot.MemoryInfo memory = new SystemSnapshot.MemoryInfo(
                Math.max(0, heap.getUsed()),
                Math.max(0, heap.getCommitted()),
                Math.max(0, runtime.maxMemory()),
                Math.max(0, nonHeap.getUsed()));

        SystemSnapshot.StorageInfo storage = new SystemSnapshot.StorageInfo(
                Path.of("").toAbsolutePath().normalize().toString(),
                config.dataDirectory().toString(),
                config.backupDirectory().toString(),
                config.logDirectory().toString(),
                config.configFile().toString(),
                config.configFileLoaded());

        return new SystemSnapshot(
                new SystemSnapshot.ApplicationInfo(
                        config.applicationName(),
                        config.version(),
                        config.colorMode().name().toLowerCase(Locale.ROOT),
                        config.logLevel().name()),
                new SystemSnapshot.RuntimeInfo(
                        System.getProperty("java.version", "unknown"),
                        System.getProperty("java.vendor", "unknown"),
                        System.getProperty("java.vm.name", "unknown"),
                        System.getProperty("java.vm.version", "unknown")),
                operatingSystem,
                memory,
                storage,
                Instant.now().toString(),
                ManagementFactory.getRuntimeMXBean().getUptime());
    }
}
