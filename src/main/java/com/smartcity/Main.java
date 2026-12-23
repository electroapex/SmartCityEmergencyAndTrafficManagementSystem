package com.smartcity;

import com.smartcity.bootstrap.ApplicationBootstrap;
import com.smartcity.cli.ExitCodes;
import com.smartcity.common.exceptions.ConfigurationException;
import com.smartcity.common.exceptions.SmartCityException;

/**
 * Process entry point. All application wiring lives in {@link ApplicationBootstrap};
 * this class only translates failures into a process exit code.
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        int exitCode;
        try (ApplicationBootstrap bootstrap = new ApplicationBootstrap()) {
            exitCode = bootstrap.run(args);
        } catch (ConfigurationException exception) {
            System.err.println("error: " + exception.getMessage());
            exitCode = ExitCodes.CONFIGURATION;
        } catch (SmartCityException exception) {
            System.err.println("error: " + exception.getMessage());
            exitCode = ExitCodes.ERROR;
        } catch (RuntimeException exception) {
            System.err.println("error: unexpected failure: " + exception.getMessage());
            if (System.getenv("SMARTCITY_DEBUG") != null) {
                exception.printStackTrace(System.err);
            }
            exitCode = ExitCodes.ERROR;
        }
        System.exit(exitCode);
    }
}
