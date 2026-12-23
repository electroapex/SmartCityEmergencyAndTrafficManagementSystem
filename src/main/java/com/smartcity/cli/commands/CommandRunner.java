package com.smartcity.cli.commands;

/**
 * Runs a command by its argument list from inside another CLI feature (for
 * example the interactive browser). Implementations create a fresh command
 * line so the caller's Picocli state is never reused.
 */
@FunctionalInterface
public interface CommandRunner {

    int run(String... args);
}
