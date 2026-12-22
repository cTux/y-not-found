package dev.ctux.ynotfound;

import dev.ctux.ynotfound.api.ClaimAccess;

import dev.tysontheember.embersteamsandclaims.claim.*;
import dev.tysontheember.embersteamsandclaims.config.Configs;
import dev.tysontheember.embersteamsandclaims.config.Rules;
import dev.tysontheember.embersteamsandclaims.protect.Protection;
import dev.tysontheember.embersteamsandclaims.server.StashStore;
import dev.tysontheember.embersteamsandclaims.team.*;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;

record EmberAccess(ServerPlayer player, MinecraftServer server, UUID id) implements ClaimAccess, SearchCache.StashPermission {
    static EmberAccess find(ServerPlayer player) {
        var server = player.getServer();
        Team team = TeamStore.get(server).party(player.getUUID());
        return team != null && team.isMember(player.getUUID()) ? new EmberAccess(player, server, team.id()) : null;
    }
    public boolean valid() { return equals(find(player)); }
    public Collection<UUID> members() { return TeamStore.get(server).party(player.getUUID()).memberIds(); }
    public List<Area> areas() {
        return ClaimStore.get(server).owned(id).stream()
            .map(o -> new Area(o.dimension(), o.pos(), o.claim().time(), o.claim())).toList();
    }
    public boolean allowed(Area area) {
        var claim = ClaimStore.get(server).get(area.dimension(), area.pos());
        return claim != null && claim.equals(area.token())
            && permitted(TeamStore.get(server), Configs.rules(), player.getUUID(), id, claim);
    }
    public boolean canUseStash() {
        Team team = TeamStore.get(server).party(player.getUUID());
        return Configs.rules().teams().stashRows() > 0 && team.can(player.getUUID(), Perm.STASH);
    }
    public long stash(dev.ctux.ynotfound.api.InventorySearch bags) {
        return canUseStash() ? bags.count(StashStore.get(server).of(id)) : 0;
    }

    static boolean permitted(TeamStore teams, Rules rules, UUID player, UUID teamId, Claim claim) {
        Team team = teams.party(player);
        return team != null && team.id().equals(teamId) && team.isMember(player)
            && teamId.equals(claim.team()) && claim.activeTenant(System.currentTimeMillis()) == null
            && Protection.canPlayer(teams, rules, player, false, claim, Flag.CONTAINERS);
    }

}
