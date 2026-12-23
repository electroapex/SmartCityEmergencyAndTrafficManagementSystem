package com.smartcity.cli;

/**
 * Process exit codes shared by all commands.
 */
public final class ExitCodes {

    public static final int OK = 0;
    public static final int ERROR = 1;
    public static final int USAGE = 2;
    public static final int NOT_IMPLEMENTED = 3;
    public static final int UNHEALTHY = 4;
    public static final int CONFIGURATION = 5;

    private ExitCodes() {
    }
}
