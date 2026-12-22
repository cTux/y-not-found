package dev.ctux.ynotfound;

import dev.ctux.ynotfound.api.ClaimAccess;

import java.util.*;
import dev.ftb.mods.ftbteams.api.*;
import dev.ftb.mods.ftbchunks.api.*;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import net.minecraft.server.level.ServerPlayer;

record FtbAccess(ServerPlayer player, UUID id, boolean chunks) implements ClaimAccess {
    static ClaimAccess find(ServerPlayer player, boolean chunks) {
        return FTBTeamsAPI.api().getManager().getTeamForPlayer(player)
            .map(team -> new FtbAccess(player, team.getId(), chunks)).orElse(null);
    }

    private Team team() {
        return FTBTeamsAPI.api().getManager().getTeamForPlayer(player).orElseThrow();
    }
    public boolean valid() {
        var team = team();
        return id.equals(team.getId()) && (team.isPartyTeam() || team.isPlayerTeam())
            && team.getMembers().contains(player.getUUID());
    }
    public Collection<UUID> members() { return team().getMembers(); }
    public List<Area> areas() { return chunks ? Chunks.areas(team()) : List.of(); }
    public boolean allowed(Area area) { return chunks && Chunks.allowed(player, id, area); }

    // FTB Teams also works on servers without FTB Chunks.
    private static class Chunks {
        static List<Area> areas(Team team) {
            var data = FTBChunksAPI.api().getManager().getOrCreateData(team);
            return data.getClaimedChunks().stream().map(claim -> {
                var pos = claim.getPos();
                return new Area(pos.dimension().location(), new net.minecraft.world.level.ChunkPos(pos.x(), pos.z()),
                    claim.getTimeClaimed(), pos);
            }).toList();
        }
        static boolean allowed(ServerPlayer player, UUID id, Area area) {
            var claim = FTBChunksAPI.api().getManager().getChunk((ChunkDimPos) area.token());
            return claim != null && area.time() == claim.getTimeClaimed()
                && id.equals(claim.getTeamData().getTeam().getId())
                && claim.getTeamData().canPlayerUse(player, FTBChunksProperties.BLOCK_INTERACT_MODE);
        }
    }
}
