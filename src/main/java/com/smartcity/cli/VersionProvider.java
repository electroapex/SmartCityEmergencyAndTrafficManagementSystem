package com.smartcity.cli;

import com.smartcity.common.utilities.AppVersion;
import picocli.CommandLine.IVersionProvider;

/**
 * Supplies multi-line version information for {@code --version}.
 */
public final class VersionProvider implements IVersionProvider {

    @Override
    public String[] getVersion() {
        return new String[]{
                AppVersion.APPLICATION_NAME + " " + AppVersion.version(),
                "Java " + System.getProperty("java.version", "unknown")
                        + " (" + System.getProperty("java.vendor", "unknown") + ")",
                System.getProperty("os.name", "unknown")
                        + " " + System.getProperty("os.version", "unknown")
                        + " " + System.getProperty("os.arch", "unknown")
        };
    }
}
