package dev.ctux.ynotfound;

import dev.ctux.ynotfound.api.ClaimAccess;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SearchCacheTest {
    private final UUID player = UUID.randomUUID(), member = UUID.randomUUID();
    private final SearchCache cache = new SearchCache();
    private final Component response = Component.literal("result");
    private final ClaimAccess.Area area = new ClaimAccess.Area(ResourceLocation.parse("example:moon"),
        new ChunkPos(1, 2), 5, "token");
    private boolean valid = true, allowed = true;
    private final ClaimAccess access = new ClaimAccess() {
        public UUID id() { return player; }
        public Collection<UUID> members() { return List.of(player, member); }
        public boolean valid() { return valid; }
        public boolean allowed(Area claim) { return allowed && claim.equals(area); }
    };
    private SearchCache.Key key(UUID requester, String target, Sources sources, boolean stash) {
        return new SearchCache.Key(requester, target, sources, player, true, stash,
            Set.copyOf(access.members()), Set.of(player), List.of(area));
    }
    private final SearchCache.Key query = key(player, "water", Sources.defaults(), true);

    @Test void expiresFiveSecondsAfterCompletionEvenAfterHits() {
        cache.put(query, response, 100);
        assertSame(response, cache.get(query, access, 5099));
        assertNull(cache.get(query, access, 5100));
        assertTrue(cache.isEmpty());
    }

    @Test void rechecksPermissionsAndClearsOnMemberLogout() {
        cache.put(query, response, 100);
        allowed = false;
        assertNull(cache.get(query, access, 101));
        allowed = true;
        valid = false;
        assertNull(cache.get(query, access, 102));
        valid = true;
        cache.logout(member);
        assertNull(cache.get(query, access, 103));
    }

    @Test void isolatesPlayersTargetsSourcesAndStashRights() {
        cache.put(query, response, 0);
        var sources = Sources.defaults();
        assertNull(cache.get(key(member, "water", sources, true), access, 1));
        assertNull(cache.get(key(player, "fluid/water", sources, true), access, 1));
        assertNull(cache.get(key(player, "water", sources.without(Sources.Kind.ARMOR), true), access, 1));
        assertNull(cache.get(key(player, "water", sources, false), access, 1));
    }
}
