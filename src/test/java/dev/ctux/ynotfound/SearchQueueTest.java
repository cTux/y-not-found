package dev.ctux.ynotfound;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class SearchQueueTest {
    @Test void overlappingSearchesFromOnePlayerBothFinish() {
        var queue = new SearchQueue();
        var player = UUID.randomUUID();
        var calls = new StringBuilder();
        assertTrue(queue.tryRequest(player, 0));
        queue.add(player, 0, () -> { calls.append('a'); return calls.length() >= 3; });
        assertTrue(queue.tryRequest(player, 2000));
        queue.add(player, 2000, () -> { calls.append('b'); return true; });
        queue.tick(() -> 0);
        queue.tick(() -> 0);
        assertEquals("aba", calls.toString());
    }

    @Test void cooldownIsPerPlayerAndIndependentOfCompletion() {
        var queue = new SearchQueue();
        var player = UUID.randomUUID();
        assertTrue(queue.tryRequest(player, 100));
        queue.add(player, 100, () -> false);
        assertTrue(queue.tryRequest(UUID.randomUUID(), 100));
        assertFalse(queue.tryRequest(player, 2099));
        assertTrue(queue.tryRequest(player, 2100));
        queue.add(player, 2100, () -> true);
        queue.tick(() -> 0);
        assertFalse(queue.tryRequest(player, 2101));
    }

    @Test void unfinishedJobsShareOneWorkLimitAndCompletedJobsLeave() {
        var queue = new SearchQueue();
        var calls = new StringBuilder();
        queue.add(UUID.randomUUID(), 0, () -> { calls.append('a'); return false; });
        queue.add(UUID.randomUUID(), 0, () -> { calls.append('b'); return true; });
        queue.add(UUID.randomUUID(), 0, () -> { calls.append('c'); return false; });
        queue.tick(() -> 0);
        assertEquals("abc" + "ac".repeat(30) + "a", calls.toString());
    }

    @Test void timeLimitCarriesTheNextTurnIntoTheNextTick() {
        var queue = new SearchQueue();
        var time = new AtomicLong();
        var calls = new StringBuilder();
        for (String name : List.of("a", "b")) {
            queue.add(UUID.randomUUID(), 0, () -> {
                calls.append(name);
                time.addAndGet(1_500_000);
                return false;
            });
        }
        queue.tick(time::get);
        assertEquals("a", calls.toString());
        queue.tick(time::get);
        assertEquals("ab", calls.toString());
    }
}
