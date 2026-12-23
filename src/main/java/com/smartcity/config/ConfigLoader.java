package com.smartcity.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcity.common.exceptions.ConfigurationException;
import com.smartcity.common.utilities.AppVersion;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

/**
 * Resolves configuration from four layers, lowest precedence first:
 * built-in defaults, an optional JSON configuration file, environment
 * variables, and {@code NO_COLOR}.
 *
 * <p>Defaults follow the XDG base directory specification on Linux:</p>
 * <ul>
 *   <li>config: {@code $XDG_CONFIG_HOME/smartcity/config.json}</li>
 *   <li>data: {@code $XDG_DATA_HOME/smartcity}</li>
 *   <li>logs: {@code $XDG_STATE_HOME/smartcity/logs}</li>
 *   <li>backups: {@code <data>/backups}</li>
 * </ul>
 */
public final class ConfigLoader {

    public static final String ENV_CONFIG_FILE = "SMARTCITY_CONFIG";
    public static final String ENV_HOME = "SMARTCITY_HOME";
    public static final String ENV_DATA_DIR = "SMARTCITY_DATA_DIR";
    public static final String ENV_BACKUP_DIR = "SMARTCITY_BACKUP_DIR";
    public static final String ENV_LOG_DIR = "SMARTCITY_LOG_DIR";
    public static final String ENV_LOG_LEVEL = "SMARTCITY_LOG_LEVEL";
    public static final String ENV_COLOR = "SMARTCITY_COLOR";
    public static final String ENV_NO_COLOR = "NO_COLOR";

    private static final String XDG_CONFIG_HOME = "XDG_CONFIG_HOME";
    private static final String XDG_STATE_HOME = "XDG_STATE_HOME";

    private final ObjectMapper mapper;

    public ConfigLoader(ObjectMapper mapper) {
        this.mapper = Objects.requireNonNull(mapper, "mapper");
    }

    public ApplicationConfig load() {
        return load(System.getenv(), Path.of(System.getProperty("user.home", ".")));
    }

    public ApplicationConfig load(Map<String, String> environment, Path homeDirectory) {
        Objects.requireNonNull(environment, "environment");
        Objects.requireNonNull(homeDirectory, "homeDirectory");
        Path home = homeDirectory.toAbsolutePath().normalize();

        Path configFile = resolveConfigFile(environment, home);
        boolean explicitConfig = hasText(environment.get(ENV_CONFIG_FILE));
        if (explicitConfig && !Files.exists(configFile)) {
            throw new ConfigurationException("Configuration file not found: " + configFile);
        }
        JsonNode document = readConfig(configFile);

        Path dataDirectory = resolvePath(
                firstText(environment.get(ENV_DATA_DIR), text(document, "dataDirectory", configFile)),
                projectHome(environment).resolve("data"),
                home,
                "data directory");

        Path backupDirectory = resolvePath(
                firstText(environment.get(ENV_BACKUP_DIR), text(document, "backupDirectory", configFile)),
                dataDirectory.resolve("backups"),
                home,
                "backup directory");

        Path logDirectory = resolvePath(
                firstText(environment.get(ENV_LOG_DIR), text(document, "logDirectory", configFile)),
                xdgDirectory(environment, XDG_STATE_HOME, home, ".local/state").resolve("smartcity").resolve("logs"),
                home,
                "log directory");

        return new ApplicationConfig(
                AppVersion.APPLICATION_NAME,
                AppVersion.version(),
                configFile,
                Files.isRegularFile(configFile),
                dataDirectory,
                backupDirectory,
                logDirectory,
                resolveColorMode(environment, document, configFile),
                resolveLogLevel(environment, document, configFile));
    }

    private Path resolveConfigFile(Map<String, String> environment, Path home) {
        Path fallback = xdgDirectory(environment, XDG_CONFIG_HOME, home, ".config")
                .resolve("smartcity")
                .resolve("config.json");
        return resolvePath(environment.get(ENV_CONFIG_FILE), fallback, home, "configuration file");
    }

    private JsonNode readConfig(Path configFile) {
        if (!Files.exists(configFile)) {
            return mapper.createObjectNode();
        }
        try {
            JsonNode document = mapper.readTree(Files.newBufferedReader(configFile, StandardCharsets.UTF_8));
            if (document == null || document.isNull()) {
                return mapper.createObjectNode();
            }
            if (!document.isObject()) {
                throw new ConfigurationException(
                        "Configuration file " + configFile + " must contain a JSON object.");
            }
            return document;
        } catch (JsonProcessingException exception) {
            throw new ConfigurationException(
                    "Invalid JSON in configuration file " + configFile + ": " + exception.getOriginalMessage(),
                    exception);
        } catch (IOException exception) {
            throw new ConfigurationException(
                    "Unable to read configuration file " + configFile + ": " + exception.getMessage(),
                    exception);
        }
    }

    private ColorMode resolveColorMode(Map<String, String> environment, JsonNode document, Path configFile) {
        String fileValue = text(document, "color", configFile);
        ColorMode mode = fileValue == null
                ? ColorMode.AUTO
                : parseColor(fileValue, "configuration file " + configFile);

        if (environment.containsKey(ENV_NO_COLOR)) {
            mode = ColorMode.NEVER;
        }
        String envValue = environment.get(ENV_COLOR);
        if (hasText(envValue)) {
            mode = parseColor(envValue, "environment variable " + ENV_COLOR);
        }
        return mode;
    }

    private LogLevel resolveLogLevel(Map<String, String> environment, JsonNode document, Path configFile) {
        String value = firstText(environment.get(ENV_LOG_LEVEL), text(document, "logLevel", configFile));
        if (value == null) {
            return LogLevel.INFO;
        }
        try {
            return LogLevel.parse(value);
        } catch (IllegalArgumentException exception) {
            throw new ConfigurationException(exception.getMessage(), exception);
        }
    }

    private static ColorMode parseColor(String value, String source) {
        try {
            return ColorMode.parse(value);
        } catch (IllegalArgumentException exception) {
            throw new ConfigurationException(
                    "Invalid color mode '" + value + "' from " + source
                            + ". Expected one of: auto, always, never.",
                    exception);
        }
    }

    private static String text(JsonNode document, String field, Path configFile) {
        JsonNode node = document.get(field);
        if (node == null || node.isNull()) {
            return null;
        }
        if (!node.isTextual()) {
            throw new ConfigurationException(
                    "Configuration field '" + field + "' in " + configFile + " must be a string.");
        }
        String value = node.asText().trim();
        return value.isEmpty() ? null : value;
    }

    private static Path resolvePath(String value, Path fallback, Path home, String setting) {
        if (!hasText(value)) {
            return fallback.toAbsolutePath().normalize();
        }
        try {
            String expanded = value;
            if (value.equals("~")) {
                expanded = home.toString();
            } else if (value.startsWith("~/") || value.startsWith("~\\")) {
                expanded = home.resolve(value.substring(2)).toString();
            }
            return Path.of(expanded).toAbsolutePath().normalize();
        } catch (InvalidPathException exception) {
            throw new ConfigurationException(
                    "Invalid path for " + setting + ": '" + value + "'.", exception);
        }
    }

    private static Path xdgDirectory(Map<String, String> environment, String variable, Path home, String fallback) {
        String value = environment.get(variable);
        if (hasText(value)) {
            try {
                return Path.of(value).toAbsolutePath().normalize();
            } catch (InvalidPathException exception) {
                throw new ConfigurationException(
                        "Invalid path in " + variable + ": '" + value + "'.", exception);
            }
        }
        return home.resolve(fallback);
    }

    /**
     * Project root used for the default {@code data/} directory. The launcher
     * exports this; direct invocations fall back to the working directory.
     */
    private static Path projectHome(Map<String, String> environment) {
        String value = environment.get(ENV_HOME);
        if (!hasText(value)) {
            return Path.of("").toAbsolutePath().normalize();
        }
        try {
            return Path.of(value).toAbsolutePath().normalize();
        } catch (InvalidPathException exception) {
            throw new ConfigurationException(
                    "Invalid path in " + ENV_HOME + ": '" + value + "'.", exception);
        }
    }

    private static String firstText(String... values) {
        for (String value : values) {
            if (hasText(value)) {
                return value;
            }
        }
        return null;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
