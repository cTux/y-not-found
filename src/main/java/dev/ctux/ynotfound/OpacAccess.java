package dev.ctux.ynotfound;

import dev.ctux.ynotfound.api.ClaimAccess;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import xaero.pac.common.server.api.OpenPACServerAPI;

// OPAC owns claims per player, even when the owner belongs to a party.
record OpacAccess(ServerPlayer player, OpenPACServerAPI api, UUID party) implements ClaimAccess {
    static ClaimAccess find(ServerPlayer player) {
        var api = OpenPACServerAPI.get(player.getServer());
        var party = api.getPartyManager().getPartyByMember(player.getUUID());
        return new OpacAccess(player, api, party == null ? null : party.getId());
    }

    public UUID id() { return party == null ? player.getUUID() : party; }
    public boolean valid() {
        var current = api.getPartyManager().getPartyByMember(player.getUUID());
        return party == null ? current == null : current != null && party.equals(current.getId());
    }
    public Collection<UUID> members() {
        if (party == null) return List.of(player.getUUID());
        var group = api.getPartyManager().getPartyById(party);
        var members = new LinkedHashSet<UUID>();
        members.add(group.getOwner().getUUID());
        group.getMemberInfoStream().forEach(member -> members.add(member.getUUID()));
        return members;
    }
    public List<Area> areas() {
        var result = new ArrayList<Area>();
        var claims = api.getServerClaimsManager();
        for (var member : members()) {
            var info = claims.getPlayerInfo(member);
            if (info == null) continue;
            for (var key : player.getServer().levelKeys()) {
                var dim = info.getDimension(key.location());
                if (dim != null) dim.getStream().forEach(list -> list.getStream().forEach(pos ->
                    result.add(new Area(key.location(), pos, 0, member))));
            }
        }
        return result;
    }
    public boolean allowed(Area area) {
        var claim = api.getServerClaimsManager().get(area.dimension(), area.pos());
        if (claim == null || !claim.getPlayerId().equals(area.token())) return false;
        var owner = claim.getPlayerId();
        if (!owner.equals(player.getUUID())) {
            var group = api.getPartyManager().getPartyByMember(owner);
            if (group == null || !group.getId().equals(party)) return false;
        }
        return api.getChunkProtection().hasChunkAccess(player.getUUID(), area.dimension(), area.pos().x, area.pos().z);
    }
}
