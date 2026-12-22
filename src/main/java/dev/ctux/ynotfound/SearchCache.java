package dev.ctux.ynotfound;

import dev.ctux.ynotfound.api.ClaimAccess;
import java.util.*;
import net.minecraft.network.chat.Component;

// Server-thread only. Cache the small chat response, never a job or inventory.
final class SearchCache {
    interface StashPermission {
        boolean canUseStash();
    }

    record Key(UUID requester, String target, Sources sources, UUID team, boolean sharing,
               boolean stash, Set<UUID> members, Set<UUID> online, List<ClaimAccess.Area> claims) {}
    private record Entry(Key key, Component response, long expires) {}
    private final Deque<Entry> entries = new ArrayDeque<>();

    boolean isEmpty() { return entries.isEmpty(); }

    void expire(long now) {
        while (!entries.isEmpty() && entries.getFirst().expires <= now) entries.removeFirst();
    }

    void logout(UUID player) {
        entries.removeIf(e -> e.key.requester.equals(player) || e.key.members.contains(player));
    }

    void put(Key key, Component response, long now) {
        expire(now);
        if (entries.size() == 128) entries.removeFirst();
        entries.addLast(new Entry(key, response, now + 5_000));
    }

    Component get(Key key, ClaimAccess access, long now) {
        expire(now);
        for (var it = entries.descendingIterator(); it.hasNext();) {
            var entry = it.next();
            if (entry.key.equals(key))
                return access.valid() && key.claims.stream().allMatch(access::allowed) ? entry.response : null;
        }
        return null;
    }
}
