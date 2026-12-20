package dev.ctux.ynotfound;

import dev.ctux.ynotfound.api.ClaimAccess;

import java.util.*;
import works.repka.rysclaims.server.*;
import works.repka.rysclaims.data.Rights;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

record RysAccess(ServerPlayer player, ClaimService service, UUID id) implements ClaimAccess {
    static ClaimAccess find(ServerPlayer player) {
        var service = ClaimsServer.service();
        var team = service.teams().teamOf(player.getUUID());
        return team == null || team.equals(ClaimService.SERVER_LAND) ? null : new RysAccess(player, service, team);
    }
    public boolean valid() { return id.equals(service.teams().teamOf(player.getUUID())); }
    public Collection<UUID> members() { return service.teams().members(id); }
    public List<Area> areas() {
        var data = service.data();
        var result = new ArrayList<Area>();
        for (String dim : data.dimensions()) {
            for (var claim : data.claims(dim).values()) {
                if (id.equals(claim.team())) result.add(new Area(ResourceLocation.parse(dim),
                    new ChunkPos(claim.pos()), 0, claim));
            }
        }
        return result;
    }
    public boolean allowed(Area area) {
        String dim = area.dimension().toString();
        long pos = area.pos().toLong();
        var claim = service.data().get(dim, pos);
        return claim != null && claim == area.token() && id.equals(claim.team()) && !claim.releasing()
            && service.leaseOf(id, dim, pos) == null && service.can(player.getUUID(), dim, pos, Rights.Action.OPEN);
    }
}
