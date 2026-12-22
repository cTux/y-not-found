package dev.ctux.ynotfound;

import java.util.*;
import java.util.function.IntUnaryOperator;
import static dev.ctux.ynotfound.PortConfig.Source.*;

// Server-thread only. The caller supplies access to the requester's own slots.
final class InventorySearch {
    static final String EMPTY = "no matches in enabled player inventories";
    private final PortConfig config;
    private final Map<UUID, Long> cooldown = new HashMap<>();

    InventorySearch(PortConfig config) { this.config = config; }

    boolean accept(UUID player, long now) {
        cooldown.values().removeIf(end -> end <= now);
        return cooldown.putIfAbsent(player, now + 2000) == null;
    }

    String locations(IntUnaryOperator inventory, IntUnaryOperator ender) {
        StringJoiner locations = new StringJoiner(", ");
        if (config.has(INVENTORY)) {
            append(locations, "hotbar", inventory, 0, 9);
            append(locations, "inventory", inventory, 9, 36);
        }
        if (config.has(ARMOR)) append(locations, "armor", inventory, 36, 40);
        if (config.has(OFFHAND)) append(locations, "offhand", inventory, 40, 41);
        if (config.has(ENDER)) append(locations, "ender chest", ender, 0, 27);
        return locations.length() == 0 ? EMPTY : locations.toString();
    }

    private static void append(StringJoiner results, String name, IntUnaryOperator count, int from, int to) {
        long amount = 0;
        for (int i = from; i < to; i++) amount += count.applyAsInt(i);
        if (amount > 0) results.add(name + " ×" + amount);
    }

    String find(UUID player, String id, IntUnaryOperator inventory, IntUnaryOperator ender) {
        if (!accept(player, System.nanoTime() / 1000000L)) return "[Y Not Found] Please wait 2 seconds.";
        return "[Y Not Found] " + id + " — " + locations(inventory, ender);
    }
}
