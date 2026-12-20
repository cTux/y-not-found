package dev.ctux.ynotfound;

import dev.ctux.ynotfound.api.ClaimAccess;

import java.util.*;
import com.tac5studios.elementsclaims.claim.Claim;
import com.tac5studios.elementsclaims.claim.ClaimStore;
import com.tac5studios.elementsclaims.api.ClaimsAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

record ElementsAccess(ServerPlayer player, int version) implements ClaimAccess.Personal, ClaimAccess.Regional {
    ElementsAccess(ServerPlayer player) { this(player, ClaimStore.version()); }
    public boolean valid() { return version == ClaimStore.version(); }
    public List<Area> areas() {
        var result = new ArrayList<Area>();
        for (var claim : ClaimStore.ownedBy(id())) {
            if (!claim.isAdmin()) claim.chunksByDim().forEach((dim, chunks) ->
                chunks.forEach(pos -> result.add(new Area(ResourceLocation.parse(dim), new ChunkPos(pos),
                    0, claim.id()))));
        }
        return result;
    }
    public boolean allowed(Area area) {
        var claim = ClaimStore.at(area.dimension().toString(), area.pos());
        return owns(claim, id(), area.token());
    }
    static boolean owns(Claim claim, UUID player, Object token) {
        return claim != null && claim.id().equals(token) && !claim.isAdmin() && claim.isOwner(player);
    }
    public boolean contains(Area area, BlockPos pos) {
        return ClaimsAPI.canOpenContainers(player, area.level(player), pos);
    }
}
