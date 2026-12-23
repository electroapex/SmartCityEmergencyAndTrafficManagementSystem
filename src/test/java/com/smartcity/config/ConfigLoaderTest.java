package com.smartcity.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartcity.common.exceptions.ConfigurationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigLoaderTest {

    @TempDir
    Path home;

    private final ConfigLoader loader = new ConfigLoader(new ObjectMapper());

    @Test
    void usesProjectDataAndXdgConfigDefaults() {
        ApplicationConfig config = loader.load(Map.of(), home);

        assertEquals(home.resolve(".config/smartcity/config.json").toAbsolutePath().normalize(),
                config.configFile());
        assertFalse(config.configFileLoaded());
        assertEquals(Path.of("data").toAbsolutePath().normalize(), config.dataDirectory());
        assertEquals(config.dataDirectory().resolve("backups"), config.backupDirectory());
        assertEquals(home.resolve(".local/state/smartcity/logs").toAbsolutePath().normalize(),
                config.logDirectory());
        assertEquals(ColorMode.AUTO, config.colorMode());
        assertEquals(LogLevel.INFO, config.logLevel());
    }

    @Test
    void readsJsonConfigurationFile() throws IOException {
        Path configFile = home.resolve("custom/config.json");
        Files.createDirectories(configFile.getParent());
        Files.writeString(configFile, """
                {
                  "dataDirectory": "city-data",
                  "backupDirectory": "/tmp/city-backups",
                  "logDirectory": "city-logs",
                  "color": "always",
                  "logLevel": "debug"
                }
                """);

        ApplicationConfig config = loader.load(
                Map.of(ConfigLoader.ENV_CONFIG_FILE, configFile.toString()), home);

        assertTrue(config.configFileLoaded());
        assertEquals(Path.of("city-data").toAbsolutePath().normalize(), config.dataDirectory());
        assertEquals(Path.of("/tmp/city-backups").toAbsolutePath().normalize(), config.backupDirectory());
        assertEquals(Path.of("city-logs").toAbsolutePath().normalize(), config.logDirectory());
        assertEquals(ColorMode.ALWAYS, config.colorMode());
        assertEquals(LogLevel.DEBUG, config.logLevel());
    }

    @Test
    void environmentOverridesFileValues() throws IOException {
        Path configFile = home.resolve("config.json");
        Files.writeString(configFile, "{\"dataDirectory\":\"from-file\",\"color\":\"always\"}");

        ApplicationConfig config = loader.load(Map.of(
                ConfigLoader.ENV_CONFIG_FILE, configFile.toString(),
                ConfigLoader.ENV_DATA_DIR, "from-env",
                ConfigLoader.ENV_COLOR, "never"), home);

        assertEquals(Path.of("from-env").toAbsolutePath().normalize(), config.dataDirectory());
        assertEquals(ColorMode.NEVER, config.colorMode());
    }

    @Test
    void noColorDisablesColorButExplicitColorEnvironmentWins() throws IOException {
        Path configFile = home.resolve("config.json");
        Files.writeString(configFile, "{\"color\":\"always\"}");

        ApplicationConfig noColor = loader.load(Map.of(
                ConfigLoader.ENV_CONFIG_FILE, configFile.toString(),
                ConfigLoader.ENV_NO_COLOR, ""), home);
        assertEquals(ColorMode.NEVER, noColor.colorMode());

        ApplicationConfig explicit = loader.load(Map.of(
                ConfigLoader.ENV_CONFIG_FILE, configFile.toString(),
                ConfigLoader.ENV_NO_COLOR, "",
                ConfigLoader.ENV_COLOR, "always"), home);
        assertEquals(ColorMode.ALWAYS, explicit.colorMode());
    }

    @Test
    void xdgEnvironmentOverridesConfigAndLogLocations() {
        ApplicationConfig config = loader.load(Map.of(
                "XDG_CONFIG_HOME", home.resolve("cfg").toString(),
                "XDG_STATE_HOME", home.resolve("state").toString()), home);

        assertEquals(home.resolve("cfg/smartcity/config.json").toAbsolutePath().normalize(),
                config.configFile());
        assertEquals(Path.of("data").toAbsolutePath().normalize(), config.dataDirectory());
        assertEquals(home.resolve("state/smartcity/logs").toAbsolutePath().normalize(),
                config.logDirectory());
    }

    @Test
    void smartCityHomeControlsTheDefaultDataDirectory() {
        Path project = home.resolve("project");

        ApplicationConfig config = loader.load(
                Map.of(ConfigLoader.ENV_HOME, project.toString()), home);

        assertEquals(project.resolve("data").toAbsolutePath().normalize(), config.dataDirectory());
        assertEquals(project.resolve("data/backups").toAbsolutePath().normalize(),
                config.backupDirectory());
    }

    @Test
    void expandsTildeInConfiguredPaths() {
        ApplicationConfig config = loader.load(
                Map.of(ConfigLoader.ENV_DATA_DIR, "~/city-data"), home);

        assertEquals(home.resolve("city-data").toAbsolutePath().normalize(), config.dataDirectory());
    }

    @Test
    void missingExplicitConfigFileIsAnError() {
        ConfigurationException exception = assertThrows(ConfigurationException.class, () -> loader.load(
                Map.of(ConfigLoader.ENV_CONFIG_FILE, home.resolve("missing.json").toString()), home));

        assertTrue(exception.getMessage().contains("not found"));
    }

    @Test
    void invalidJsonIsReportedWithFileName() throws IOException {
        Path configFile = home.resolve("broken.json");
        Files.writeString(configFile, "{ not json");

        ConfigurationException exception = assertThrows(ConfigurationException.class, () -> loader.load(
                Map.of(ConfigLoader.ENV_CONFIG_FILE, configFile.toString()), home));

        assertTrue(exception.getMessage().contains("Invalid JSON"));
        assertTrue(exception.getMessage().contains(configFile.toString()));
    }

    @Test
    void invalidColorModeIsRejected() throws IOException {
        Path configFile = home.resolve("color.json");
        Files.writeString(configFile, "{\"color\":\"rainbow\"}");

        ConfigurationException exception = assertThrows(ConfigurationException.class, () -> loader.load(
                Map.of(ConfigLoader.ENV_CONFIG_FILE, configFile.toString()), home));

        assertTrue(exception.getMessage().contains("rainbow"));
    }

    @Test
    void nonStringFieldIsRejected() throws IOException {
        Path configFile = home.resolve("typed.json");
        Files.writeString(configFile, "{\"dataDirectory\":42}");

        ConfigurationException exception = assertThrows(ConfigurationException.class, () -> loader.load(
                Map.of(ConfigLoader.ENV_CONFIG_FILE, configFile.toString()), home));

        assertTrue(exception.getMessage().contains("dataDirectory"));
    }
}
