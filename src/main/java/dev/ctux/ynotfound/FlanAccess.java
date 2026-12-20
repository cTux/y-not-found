package dev.ctux.ynotfound;

import dev.ctux.ynotfound.api.ClaimAccess;

import java.util.*;
import io.github.flemmli97.flan.api.permission.BuiltinPermission;
import io.github.flemmli97.flan.claim.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

record FlanAccess(ServerPlayer player) implements ClaimAccess.Personal, ClaimAccess.Regional {
    // Keep immutable bounds to detect a resize or new subclaim before returning results.
    record Region(UUID claim, ClaimBox box, List<ClaimBox> excluded) {
        boolean contains(BlockPos pos) {
            if (!box.insideClaim(pos)) return false;
            for (var subclaim : excluded) if (subclaim.insideClaim(pos)) return false;
            return true;
        }
        Region(Claim claim) {
            this(claim.getClaimID(), claim.getDimensions(),
                claim.getAllSubclaims().stream().map(Claim::getDimensions).toList());
        }
    }
    public List<Area> areas() {
        var result = new ArrayList<Area>();
        for (var level : player.getServer().getAllLevels()) {
            var store = ClaimStorage.get(level);
            var positions = new LinkedHashMap<ChunkPos, List<Region>>();
            for (var claim : store.getClaims().getOrDefault(id(), Set.of())) {
                if (claim.isAdminClaim() || claim.isSubclaim() || !id().equals(claim.getOwner())) continue;
                var region = new Region(claim);
                var box = region.box();
                var min = new ChunkPos(box.minX() >> 4, box.minZ() >> 4);
                var max = new ChunkPos(box.maxX() >> 4, box.maxZ() >> 4);
                ChunkPos.rangeClosed(min, max).limit(16384).forEach(pos ->
                    positions.computeIfAbsent(pos, k -> new ArrayList<>()).add(region));
            }
            positions.forEach((pos, regions) -> result.add(new Area(level.dimension().location(), pos, 0, regions)));
        }
        return result;
    }
    public boolean allowed(Area area) {
        var level = area.level(player);
        if (level == null) return false;
        var store = ClaimStorage.get(level);
        for (Object token : (List<?>) area.token()) {
            var region = (Region) token;
            var claim = store.getFromUUID(region.claim());
            if (claim == null || !id().equals(claim.getOwner()) || claim.isAdminClaim()
                    || !region.equals(new Region(claim))) return false;
        }
        return true;
    }
    public boolean contains(Area area, BlockPos pos) {
        var claim = ClaimStorage.get(area.level(player)).getClaimAt(pos);
        return claim != null && !claim.isAdminClaim() && !claim.isSubclaim() && id().equals(claim.getOwner())
            && claim.insideClaim(pos) && claim.getSubClaim(pos) == null
            && ((List<?>) area.token()).stream().anyMatch(r -> r instanceof Region region
                && region.claim().equals(claim.getClaimID()) && region.contains(pos))
            && claim.canInteract(player, BuiltinPermission.OPENCONTAINER, pos, false);
    }
}
