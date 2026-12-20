package example;

import dev.ctux.ynotfound.api.ClaimAccess;
import dev.ctux.ynotfound.api.RegisterSearchIntegrationsEvent;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.items.IItemHandler;

// Implement the three hooks with your own mod's data. Load this class only when Y Not Found is present.
public final class SearchAddon {
    public interface Claims {
        List<ClaimAccess.Area> owned(ServerPlayer requester);
        boolean canOpen(ServerPlayer requester, ResourceLocation dimension, ChunkPos pos, Object claimToken);
    }

    public interface Crate {
        Container localContentsVisibleTo(java.util.UUID requester);
    }

    public interface Pouches {
        IItemHandler contentsVisibleTo(ItemStack pouch, java.util.UUID requester);
        IItemHandler wornBy(ServerPlayer owner, java.util.UUID requester);
    }

    record PersonalClaims(ServerPlayer player, Claims claims) implements ClaimAccess.Personal {
        public List<Area> areas() { return claims.owned(player); }

        public boolean allowed(Area area) {
            return claims.canOpen(player, area.dimension(), area.pos(), area.token());
        }
    }

    public static void install(Claims claims, Pouches pouches) {
        NeoForge.EVENT_BUS.addListener((RegisterSearchIntegrationsEvent event) -> {
            var registry = event.registrar();
            registry.claims("exampleclaims", player -> new PersonalClaims(player, claims));
            registry.block(ResourceLocation.parse("examplecrates:crate"), (block, search) -> {
                if (!(block instanceof Crate crate)) return 0;
                var contents = crate.localContentsVisibleTo(search.requester());
                return contents == null ? 0 : search.count(contents);
            });
            registry.portableItem(ResourceLocation.parse("examplepouches:pouch"), (stack, search) -> {
                var contents = pouches.contentsVisibleTo(stack, search.requester());
                return contents == null ? 0 : search.count(contents);
            });
            registry.equipment(ResourceLocation.parse("examplepouches:belt"), (owner, search) -> {
                var belt = pouches.wornBy(owner, search.requester());
                return belt == null ? 0 : search.count(belt);
            });
        });
    }
}
