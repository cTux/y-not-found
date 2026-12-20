package dev.ctux.ynotfound.api;

import java.util.UUID;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** One synchronous read. Do not retain this object or mutate inventories. */
public interface InventorySearch {
    UUID requester();
    /** Exactly one of item() and fluid() is non-null. */
    Item item();
    Fluid fluid();
    long count(ItemStack stack);
    long count(Container container);
    long count(IItemHandler slots);
    long count(IFluidHandler tanks);
    /** True once per backing store across this entire search. */
    boolean first(String namespace, UUID storageId);
}
