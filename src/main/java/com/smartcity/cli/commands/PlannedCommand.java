package com.smartcity.cli.commands;

import com.smartcity.common.exceptions.FeatureNotAvailableException;

import java.util.concurrent.Callable;

/**
 * Base for commands whose business operation is scheduled for a later phase.
 * Running one is an explicit, honest no-op rather than simulated output.
 */
public abstract class PlannedCommand extends BaseCommand implements Callable<Integer> {

    @Override
    public Integer call() {
        return unavailable();
    }

    /**
     * Reports that the command's operation is not implemented yet. Declared
     * to return {@code Integer} so validating subclasses can end with
     * {@code return unavailable();}.
     */
    protected final Integer unavailable() {
        throw new FeatureNotAvailableException(
                "The '" + spec.qualifiedName()
                        + "' command is not available in the current development phase; run '"
                        + spec.qualifiedName() + " --help' for its planned interface.");
    }
}
