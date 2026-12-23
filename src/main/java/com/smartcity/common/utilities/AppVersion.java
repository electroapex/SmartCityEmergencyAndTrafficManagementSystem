package com.smartcity.common.utilities;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Application identity and build version, loaded from the Maven-filtered
 * {@code smartcity-version.properties} resource.
 */
public final class AppVersion {

    public static final String APPLICATION_NAME = "SmartCity Command Center";
    public static final String COMMAND_NAME = "smartcity";

    private static final String FALLBACK_VERSION = "dev";
    private static final String VERSION_RESOURCE = "/smartcity-version.properties";
    private static final String VERSION = loadVersion();

    private AppVersion() {
    }

    public static String version() {
        return VERSION;
    }

    private static String loadVersion() {
        try (InputStream stream = AppVersion.class.getResourceAsStream(VERSION_RESOURCE)) {
            if (stream == null) {
                return FALLBACK_VERSION;
            }
            Properties properties = new Properties();
            properties.load(stream);
            String version = properties.getProperty("application.version", FALLBACK_VERSION).trim();
            return version.isEmpty() ? FALLBACK_VERSION : version;
        } catch (IOException exception) {
            return FALLBACK_VERSION;
        }
    }
}
