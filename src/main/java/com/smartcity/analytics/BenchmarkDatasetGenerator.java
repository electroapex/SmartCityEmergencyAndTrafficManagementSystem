package com.smartcity.analytics;

import com.smartcity.domain.enums.TrafficPhase;
import com.smartcity.domain.models.TrafficSignal;
import com.smartcity.domain.models.TrafficTiming;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Deterministic dataset generators for reproducible algorithm benchmarks.
 */
public final class BenchmarkDatasetGenerator {

    private BenchmarkDatasetGenerator() {
    }

    public static List<TrafficSignal> trafficSignals(int count, int cycleSeconds, long seed) {
        Random random = new Random(seed);
        TrafficPhase[] phases = TrafficPhase.values();
        List<TrafficSignal> signals = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int minG = 5 + random.nextInt(5);
            int maxG = minG + 10 + random.nextInt(15);
            int curG = minG + random.nextInt(maxG - minG + 1);
            int vehicles = random.nextInt(120);
            signals.add(new TrafficSignal(
                    String.format("S%04d", i + 1),
                    "Intersection " + (i + 1),
                    phases[i % phases.length],
                    vehicles,
                    vehicles * 8L,
                    new TrafficTiming(minG, maxG, curG, cycleSeconds)));
        }
        return signals;
    }

    public static List<String> cacheKeys(int count, long seed) {
        Random random = new Random(seed);
        List<String> keys = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            keys.add("H" + (1000 + random.nextInt(Math.max(1, count / 4))));
        }
        return keys;
    }

    public static String messageText(int length, long seed) {
        Random random = new Random(seed);
        String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz0123456789 ";
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(alphabet.charAt(random.nextInt(alphabet.length())));
        }
        return sb.toString();
    }
}
