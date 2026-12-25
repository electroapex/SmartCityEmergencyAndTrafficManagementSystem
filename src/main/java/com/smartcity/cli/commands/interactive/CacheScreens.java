package com.smartcity.cli.commands.interactive;

import com.smartcity.algorithms.HospitalLRUCache;
import com.smartcity.cli.formatters.TuiTheme;
import com.smartcity.domain.models.CacheStatistics;

import java.util.ArrayList;
import java.util.List;

/**
 * Hospital LRU Cache Management screens (Phase 12).
 */
public final class CacheScreens {

    private static final HospitalLRUCache<String, String> SIMULATION_CACHE =
            new HospitalLRUCache<>(4);

    private CacheScreens() {
    }

    public static TuiScreen menu(TuiContext context) {
        TuiTheme style = ScreenSupport.style(context);
        return new MenuScreen("LRU Cache Management", List.of(
                MenuItem.of("View Cache",
                        "View cached hospital and patient entries with capacity and occupancy",
                        () -> ScreenResult.push(viewCache(context, style))),
                MenuItem.of("Inspect Cache Entries",
                        "Display the doubly linked list order from HEAD (MRU) to TAIL (LRU)",
                        () -> ScreenResult.push(inspectList(context.hospitals().cacheEntriesMostRecentFirst(),
                                "Hospital LRU Cache Order", style))),
                MenuItem.of("Change Cache Capacity",
                        "Resize the hospital LRU cache and evict tail entries if needed",
                        () -> ScreenResult.push(resizeForm(context, style))),
                MenuItem.of("Simulate Cache Operations",
                        "Run insert, access, update, remove or resize on a separate simulation cache",
                        () -> ScreenResult.push(simulationMenu(style))),
                MenuItem.of("View Cache Statistics",
                        "Show total requests, hits, misses, hit ratio, evictions and occupancy",
                        () -> ScreenResult.push(statsScreen(context.hospitals().cacheStatistics(),
                                "Hospital LRU Cache Statistics", style))),
                MenuItem.of("Clear Cache",
                        "Remove all entries from the hospital LRU cache",
                        () -> ScreenResult.push(new ConfirmationScreen(
                                "Clear Hospital Cache",
                                List.of("Remove all cached hospital and patient entries?"),
                                "Clear",
                                "Cancel",
                                true,
                                () -> {
                                    context.hospitals().clearCache();
                                    return ScreenResult.replace(ScreenSupport.success(
                                            style,
                                            "Cache Cleared",
                                            "All entries were removed from the hospital LRU cache.",
                                            List.of("Statistics were preserved.")));
                                },
                                ScreenResult::pop,
                                style))),
                MenuItem.of("Return to Dashboard",
                        "Return to the main dashboard",
                        ScreenResult::pop)
        ), ScreenResult::pop, style);
    }

    private static TuiScreen viewCache(TuiContext context, TuiTheme style) {
        return new TableScreen<>(
                "Cached Entries (MRU to LRU)",
                () -> context.hospitals().cacheEntriesMostRecentFirst(),
                List.of(
                        TableColumn.of("Key", HospitalLRUCache.CacheEntry::key),
                        TableColumn.of("Value", entry -> String.valueOf(entry.value()))),
                entry -> ScreenResult.push(new InfoScreen(
                        "Cache Entry " + entry.key(),
                        () -> List.of(
                                "Key:   " + entry.key(),
                                "Value: " + entry.value()),
                        ScreenResult::pop,
                        style)),
                ScreenResult::pop,
                style);
    }

    private static <V> TuiScreen inspectList(
            List<HospitalLRUCache.CacheEntry<String, V>> entries,
            String title,
            TuiTheme style) {
        return new InfoScreen(
                title,
                () -> {
                    List<String> lines = new ArrayList<>();
                    lines.add("HEAD (Most Recently Used)");
                    if (entries.isEmpty()) {
                        lines.add("  |");
                        lines.add("  v");
                        lines.add("[empty]");
                    } else {
                        for (int i = 0; i < entries.size(); i++) {
                            lines.add("  |");
                            lines.add("  v");
                            String tag = i == 0 ? "  <-- MRU"
                                    : (i == entries.size() - 1 ? "  <-- LRU" : "");
                            lines.add("[" + entries.get(i).key() + "]" + tag);
                        }
                    }
                    lines.add("  |");
                    lines.add("  v");
                    lines.add("TAIL (Least Recently Used)");
                    return lines;
                },
                ScreenResult::pop,
                style);
    }

    private static TuiScreen resizeForm(TuiContext context, TuiTheme style) {
        List<FormField> fields = List.of(
                TextField.required("capacity", "New Capacity", FormValidators.positiveInteger()));
        return new FormScreen("Change Cache Capacity", fields, form -> {
            int newCapacity = form.integer("capacity");
            context.hospitals().setCacheCapacity(newCapacity);
            CacheStatistics stats = context.hospitals().cacheStatistics();
            return ScreenResult.replace(ScreenSupport.success(
                    style,
                    "Capacity Updated",
                    "Hospital LRU cache capacity is now " + stats.capacity() + ".",
                    List.of(
                            "Current size: " + stats.size(),
                            "Evictions: " + stats.evictions())));
        }, ScreenResult::pop, style);
    }

    private static TuiScreen statsScreen(CacheStatistics stats, String title, TuiTheme style) {
        return new InfoScreen(
                title,
                () -> List.of(
                        "Capacity:         " + stats.capacity(),
                        "Current size:     " + stats.size(),
                        "Occupancy:        " + String.format("%.1f%%",
                                (stats.size() * 100.0) / stats.capacity()),
                        "Total requests:   " + stats.requests(),
                        "Cache hits:       " + stats.hits(),
                        "Cache misses:     " + stats.misses(),
                        "Hit ratio:        " + String.format("%.1f%%", stats.hitRatio() * 100.0),
                        "Miss ratio:       " + String.format("%.1f%%", stats.missRatio() * 100.0),
                        "Evictions:        " + stats.evictions()),
                ScreenResult::pop,
                style);
    }

    private static TuiScreen simulationMenu(TuiTheme style) {
        return new MenuScreen("LRU Cache Simulation (Isolated)", List.of(
                MenuItem.of("Put / Update Key", "Insert or update a key-value pair in the simulation cache",
                        () -> ScreenResult.push(new FormScreen("Simulate Put",
                                List.of(
                                        TextField.required("key", "Key"),
                                        TextField.required("value", "Value")),
                                form -> {
                                    SIMULATION_CACHE.put(form.text("key"), form.text("value"));
                                    return ScreenResult.replace(inspectList(
                                            SIMULATION_CACHE.entriesMostRecentFirst(),
                                            "Simulation State (After Put)", style));
                                },
                                ScreenResult::pop, style))),
                MenuItem.of("Access Key (Get)", "Look up a key and promote it to HEAD if present",
                        () -> ScreenResult.push(new FormScreen("Simulate Get",
                                List.of(TextField.required("key", "Key")),
                                form -> {
                                    SIMULATION_CACHE.get(form.text("key"));
                                    return ScreenResult.replace(inspectList(
                                            SIMULATION_CACHE.entriesMostRecentFirst(),
                                            "Simulation State (After Get)", style));
                                },
                                ScreenResult::pop, style))),
                MenuItem.of("Remove Key", "Delete a key from the simulation cache",
                        () -> ScreenResult.push(new FormScreen("Simulate Remove",
                                List.of(TextField.required("key", "Key")),
                                form -> {
                                    SIMULATION_CACHE.remove(form.text("key"));
                                    return ScreenResult.replace(inspectList(
                                            SIMULATION_CACHE.entriesMostRecentFirst(),
                                            "Simulation State (After Remove)", style));
                                },
                                ScreenResult::pop, style))),
                MenuItem.of("Change Simulation Capacity", "Resize the isolated simulation cache",
                        () -> ScreenResult.push(new FormScreen("Simulation Capacity",
                                List.of(TextField.required("capacity", "New Capacity",
                                        FormValidators.positiveInteger())),
                                form -> {
                                    SIMULATION_CACHE.setCapacity(form.integer("capacity"));
                                    return ScreenResult.replace(inspectList(
                                            SIMULATION_CACHE.entriesMostRecentFirst(),
                                            "Simulation State (After Resize)", style));
                                },
                                ScreenResult::pop, style))),
                MenuItem.of("View Simulation Statistics", "Inspect hit/miss/eviction counters for the simulation cache",
                        () -> ScreenResult.push(statsScreen(SIMULATION_CACHE.statistics(),
                                "Simulation Cache Statistics", style))),
                MenuItem.of("Back", "Return to LRU Cache Management", ScreenResult::pop)
        ), ScreenResult::pop, style);
    }
}
