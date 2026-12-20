package dev.ctux.ynotfound;

import dev.ctux.ynotfound.api.ClaimAccess;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

final class Access {
    record Grant(ClaimAccess access, String provider, UUID id) {
        UUID historyId() {
            return UUID.nameUUIDFromBytes((provider + "/" + id)
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    static Grant personal(ServerPlayer player) {
        return new Grant((ClaimAccess.Personal) () -> player, "personal", player.getUUID());
    }

    record Standalone(ServerPlayer player) implements ClaimAccess.Personal {
        public boolean allowed(Area area) {
            var server = player.getServer();
            return server.isSingleplayerOwner(player.getGameProfile()) && !server.isPublished();
        }
        public List<Area> areas() {
            if (!allowed(null)) return List.of();
            return ChunkPos.rangeClosed(player.chunkPosition(), 1)
                .map(pos -> new Area(player.level().dimension().location(), pos, 0, null)).toList();
        }
    }
}
