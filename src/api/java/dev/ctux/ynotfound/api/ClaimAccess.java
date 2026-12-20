package dev.ctux.ynotfound.api;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.ChunkPos;

/** Server-side authorization for one requester. Recheck live permissions in valid and allowed. */
public interface ClaimAccess {
    /** Use time zero to disable history. The token is returned unchanged to the provider. */
    record Area(ResourceLocation dimension, ChunkPos pos, long time, Object token) {
        public ServerLevel level(ServerPlayer player) {
            return player.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, dimension));
        }
    }
    /** Stable party ID or the requester UUID for personal access. A change cancels the search. */
    UUID id();
    /** Current authorized inventory owners, including the requester, each once. */
    Collection<UUID> members();
    /** Checked on each search step. Return false if membership or region bounds changed. */
    boolean valid();
    /** One entry per dimension and chunk. Enumeration must not load chunks. */
    default List<Area> areas() { return List.of(); }
    /** Recheck the area token and current container permissions before scanning and reporting. */
    default boolean allowed(Area area) { return false; }
    /** Count only a currently permitted shared stash, independently of personal inventories. */
    default long stash(InventorySearch bags) { return 0; }

    interface Personal extends ClaimAccess {
        ServerPlayer player();
        default UUID id() { return player().getUUID(); }
        default Collection<UUID> members() { return List.of(id()); }
        default boolean valid() { return true; }
    }

    /** Additional per-position filter for partial chunks. The area must also pass allowed(). */
    interface Regional extends ClaimAccess {
        boolean contains(Area area, BlockPos pos);
    }
}
