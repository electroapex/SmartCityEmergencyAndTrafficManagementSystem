package com.smartcity.persistence;

import com.smartcity.common.exceptions.DataAccessException;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Applies a sequence of repository mutations with compensating rollback.
 *
 * <p>Each step pairs a write with the inverse write. If a later step fails, the
 * already-applied steps are rolled back in reverse order. Rollback failures are
 * attached as suppressed exceptions so the caller can report that manual
 * recovery may be required.</p>
 */
public final class RepositoryTransaction {

    private final List<Step> steps = new ArrayList<>();
    private boolean finished;

    public void add(Runnable apply, Runnable rollback) {
        if (finished) {
            throw new IllegalStateException("This transaction has already finished");
        }
        steps.add(new Step(
                Objects.requireNonNull(apply, "apply"),
                Objects.requireNonNull(rollback, "rollback")));
    }

    public void commit() {
        if (finished) {
            throw new IllegalStateException("This transaction has already finished");
        }
        finished = true;

        List<Step> applied = new ArrayList<>();
        try {
            for (Step step : steps) {
                step.apply().run();
                applied.add(step);
            }
        } catch (RuntimeException failure) {
            for (int index = applied.size() - 1; index >= 0; index--) {
                try {
                    applied.get(index).rollback().run();
                } catch (RuntimeException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
            }
            throw new DataAccessException(
                    "Persistence transaction failed: " + failure.getMessage()
                            + ". Applied changes were rolled back where possible.",
                    failure);
        }
    }

    private record Step(Runnable apply, Runnable rollback) {
    }
}
