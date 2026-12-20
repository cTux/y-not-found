package dev.ctux.ynotfound.api;

import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.Event;

/** Posted on NeoForge.EVENT_BUS once per server start. Register synchronously. */
public final class RegisterSearchIntegrationsEvent extends Event {
    @FunctionalInterface
    public interface Reader<T> {
        /** Return a non-negative item count or mB. Read only authorized, local contents. */
        long count(T source, InventorySearch search);
    }

    public interface Registrar {
        /** Return null if the player has no grant. Multiple providers require explicit selection. */
        void claims(String modId, Function<ServerPlayer, ClaimAccess> provider);
        /** One exclusive reader per block namespace, after claim, loot and lock checks. */
        void blocks(String namespace, Reader<BlockEntity> reader);
        /** One exact block ID. Other blocks keep their own readers or normal fallback. */
        void block(ResourceLocation blockId, Reader<BlockEntity> reader);
        /** Read only the contents. The outer item is counted separately. */
        void portable(String namespace, Reader<ItemStack> reader);
        /** One exact item ID, including its fluid contents. Leaves sibling items untouched. */
        void portableItem(ResourceLocation itemId, Reader<ItemStack> reader);
        /** A distinct online inventory. The owner may differ from search.requester(). */
        void equipment(ResourceLocation id, Reader<ServerPlayer> reader);
    }

    private final Registrar registrar;

    public RegisterSearchIntegrationsEvent(Registrar registrar) {
        this.registrar = registrar;
    }

    public Registrar registrar() { return registrar; }
}
