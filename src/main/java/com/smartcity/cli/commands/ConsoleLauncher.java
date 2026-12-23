package com.smartcity.cli.commands;

/**
 * Starts the interactive console. Kept behind a small interface so the root
 * command can offer a dashboard without eagerly constructing every service.
 */
@FunctionalInterface
public interface ConsoleLauncher {

    int launch();
}
