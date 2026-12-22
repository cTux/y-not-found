package dev.ctux.ynotfound.api;

import java.util.UUID;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

/** Vanilla subset of the add-on inventory contract used by ClaimAccess. */
public interface InventorySearch {
    UUID requester();
    Item item();
    Fluid fluid();
    long count(ItemStack stack);
    long count(Container container);
    boolean first(String namespace, UUID storageId);
}
