package dev.ctux.ynotfound;

import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;

// Server-thread only. Each unfinished scan goes to the back, even across tick boundaries.
final class SearchQueue {
    private final Deque<BooleanSupplier> jobs = new ArrayDeque<>();
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    boolean tryRequest(UUID player, long now) {
        cooldowns.values().removeIf(end -> end <= now);
        // Keep a short throttle even for ambiguous or invalid queries.
        return cooldowns.putIfAbsent(player, now + 1_000) == null;
    }

    void add(UUID player, long now, BooleanSupplier step) {
        accepted(player, now);
        jobs.addLast(step);
    }

    void accepted(UUID player, long now) {
        cooldowns.put(player, now + 2_000);
    }

    void tick(LongSupplier nanos) {
        if (jobs.isEmpty()) return;
        long start = nanos.getAsLong();
        for (int work = 0; work < 64 && !jobs.isEmpty() && nanos.getAsLong() - start < 1_500_000; work++) {
            var step = jobs.removeFirst();
            if (!step.getAsBoolean()) jobs.addLast(step);
        }
    }
}
