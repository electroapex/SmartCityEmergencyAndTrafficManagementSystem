package com.smartcity.config;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Immutable, fully resolved application configuration.
 *
 * <p>All paths are absolute and normalized. The configuration file path is
 * always present; {@link #configFileLoaded()} indicates whether it existed and
 * was read.</p>
 */
public record ApplicationConfig(
        String applicationName,
        String version,
        Path configFile,
        boolean configFileLoaded,
        Path dataDirectory,
        Path backupDirectory,
        Path logDirectory,
        ColorMode colorMode,
        LogLevel logLevel) {

    public ApplicationConfig {
        applicationName = requireText(applicationName, "applicationName");
        version = requireText(version, "version");
        configFile = normalize(configFile, "configFile");
        dataDirectory = normalize(dataDirectory, "dataDirectory");
        backupDirectory = normalize(backupDirectory, "backupDirectory");
        logDirectory = normalize(logDirectory, "logDirectory");
        colorMode = Objects.requireNonNull(colorMode, "colorMode");
        logLevel = Objects.requireNonNull(logLevel, "logLevel");
    }

    public String configDescription() {
        return configFileLoaded
                ? configFile.toString()
                : configFile + " (not found; defaults in use)";
    }

    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name);
        String stripped = value.strip();
        if (stripped.isEmpty()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return stripped;
    }

    private static Path normalize(Path path, String name) {
        return Objects.requireNonNull(path, name).toAbsolutePath().normalize();
    }
}
