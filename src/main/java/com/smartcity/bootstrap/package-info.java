/**
 * Application startup and dependency wiring.
 *
 * <p>{@link ApplicationBootstrap} owns the lifecycle: it loads configuration,
 * builds the dependency container, configures Picocli, executes the command,
 * and closes resources in reverse order. The CLI tree can grow without changes
 * here because commands are constructed on demand by
 * {@link DependencyCommandFactory}.</p>
 */
package com.smartcity.bootstrap;
