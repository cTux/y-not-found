package dev.ctux.ynotfound;

import java.util.*;
import com.tac5studios.elementsclaims.claim.Claim;
import com.tac5studios.elementsclaims.claim.ClaimStore;
import io.github.flemmli97.flan.claim.ClaimBox;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClaimDataTest {
    static { TestBootstrap.start(); }

    @Test void flanExcludesVerticalNeighborsSubclaimsAndUnclaimedPartsOfAChunk() {
        var id = UUID.randomUUID();
        var box = new ClaimBox(-3, 50, -8, 7, 90, 3);
        var sub = new ClaimBox(1, 55, -2, 3, 70, 2);
        var region = new FlanAccess.Region(id, box, List.of(sub));
        assertTrue(region.contains(new BlockPos(-2, 60, -1)));
        assertFalse(region.contains(new BlockPos(2, 60, 1)));
        assertFalse(region.contains(new BlockPos(8, 60, 1)));
        assertFalse(region.contains(new BlockPos(-2, 49, -1)));
        assertNotEquals(region, new FlanAccess.Region(id, box, List.of()));
    }

    @Test void elementsRejectsTransfersAdminLandReplacementAndEdits() {
        UUID player = UUID.randomUUID();
        var claim = Claim.create(player, false, "test", "minecraft:overworld");
        assertTrue(ElementsAccess.owns(claim, player, claim.id()));
        assertFalse(ElementsAccess.owns(claim, player, UUID.randomUUID()));
        claim.setOwner(UUID.randomUUID());
        assertFalse(ElementsAccess.owns(claim, player, claim.id()));
        var admin = Claim.create(player, true, "admin", "minecraft:overworld");
        assertFalse(ElementsAccess.owns(admin, player, admin.id()));
        var access = new ElementsAccess(null);
        assertTrue(access.valid());
        ClaimStore.markDirty();
        assertFalse(access.valid());
    }
}
