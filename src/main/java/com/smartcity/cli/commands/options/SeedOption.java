package com.smartcity.cli.commands.options;

import com.smartcity.cli.validation.NonNegativeIntegerConverter;
import picocli.CommandLine.Option;

/**
 * Reproducible random seed for simulation, algorithm and benchmark commands.
 */
public final class SeedOption {

    @Option(
            names = "--seed",
            paramLabel = "N",
            defaultValue = "0",
            converter = NonNegativeIntegerConverter.class,
            description = "Random seed for reproducible output (default: ${DEFAULT-VALUE}).")
    private int seed;

    public int seed() {
        return seed;
    }
}
