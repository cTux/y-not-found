package dev.ctux.ynotfound;

import dev.ctux.ynotfound.api.ClaimAccess;

import java.util.*;
import earth.terrarium.cadmus.api.claims.ClaimApi;
import earth.terrarium.cadmus.api.teams.*;
import earth.terrarium.cadmus.common.protections.Protections;
import net.minecraft.server.level.ServerPlayer;

// Players may belong to several teams. Never pool their personal inventories.
record CadmusAccess(ServerPlayer player) implements ClaimAccess.Personal {
    public List<Area> areas() {
        var result = new ArrayList<Area>();
        for (var level : player.getServer().getAllLevels()) {
            for (var team : TeamApi.API.getTeamsList(level, player.getGameProfile())) {
                if (team.isAdmin()) continue;
                ClaimApi.API.getOwnedClaims(level, team).ifPresent(map ->
                    map.keySet().forEach(pos -> result.add(new Area(level.dimension().location(), pos, 0, team))));
            }
        }
        return result;
    }
    public boolean allowed(Area area) {
        var level = area.level(player);
        var team = (TeamId) area.token();
        return level != null && !team.isAdmin()
            && ClaimApi.API.getClaim(level, area.pos()).filter(c -> team.equals(c.team())).isPresent()
            && TeamApi.API.isMember(level, player.getGameProfile(), team)
            && Protections.BLOCK_INTERACTIONS.isPlayerAllowed(level, player.getGameProfile(), team);
    }
}
