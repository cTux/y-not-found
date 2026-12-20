package dev.ctux.ynotfound;

import dev.ctux.ynotfound.api.ClaimAccess;

import java.util.*;
import dev.xmat5.holdfast.server.claims.ClaimManager;
import dev.xmat5.holdfast.server.claims.model.ClaimType;
import top.leonx.territory.integration.FactionsBridge;
import top.leonx.territory.world.Interaction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

record HoldfastAccess(ServerPlayer player) implements ClaimAccess.Personal {
    public List<Area> areas() {
        var server = player.getServer();
        var claims = ClaimManager.get(server);
        var result = new ArrayList<Area>();
        claims.getPlayerCoreChunks(id()).forEach((dim, positions) ->
            positions.forEach(pos -> result.add(new Area(dim.location(), new ChunkPos(pos), 0, id().toString()))));
        var faction = FactionsBridge.factionNameOf(server, id());
        if (faction != null && !faction.isBlank()) claims.getFactionChunks(faction).forEach((dim, positions) ->
            positions.forEach(pos -> result.add(new Area(dim.location(), new ChunkPos(pos), 0, faction))));
        return result;
    }
    public boolean allowed(Area area) {
        var level = area.level(player);
        if (level == null) return false;
        var server = player.getServer();
        var claim = ClaimManager.get(server).getClaim(level.dimension(), area.pos());
        if (claim == null || !area.token().equals(claim.owner)) return false;
        boolean owned = claim.type == ClaimType.CORE && id().toString().equals(claim.owner)
            || claim.type == ClaimType.FACTION && claim.owner.equals(FactionsBridge.factionNameOf(server, id()));
        return owned && FactionsBridge.decide(player, level.dimension(), area.pos(), Interaction.CONTAINER)
            == FactionsBridge.Decision.ALLOW;
    }
}
