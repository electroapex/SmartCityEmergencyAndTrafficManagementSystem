/**
 * Configuration model and loading.
 *
 * <p>Configuration is resolved once during bootstrap and then treated as an
 * immutable value throughout the application. The CLI never reads JSON files
 * directly; it receives configuration through dependency injection.</p>
 *
 * <p>Precedence (lowest to highest): defaults, JSON configuration file,
 * environment variables, {@code NO_COLOR}.</p>
 */
package com.smartcity.config;
