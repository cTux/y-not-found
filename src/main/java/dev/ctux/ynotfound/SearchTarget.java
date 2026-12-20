package dev.ctux.ynotfound;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.material.*;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

record SearchTarget(ResourceLocation id, Item item, Fluid fluid) {
    static SearchTarget resolve(ResourceLocation id, boolean isFluid) {
        if (isFluid) {
            Fluid fluid = BuiltInRegistries.FLUID.get(id);
            return fluid == Fluids.EMPTY ? null : new SearchTarget(id, null, fluid);
        }
        Item item = BuiltInRegistries.ITEM.get(id);
        return item == Items.AIR ? null : new SearchTarget(id, item, null);
    }

    String key() {
        return fluid == null ? id.toString() : "fluid/" + id;
    }

    long count(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        if (item != null) return stack.is(item) ? stack.getCount() : 0;
        if (stack.has(DataComponents.LOCK)) return 0;
        // Query a single copy so stacked containers are counted once per item.
        var handler = stack.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
        return count(handler) * stack.getCount();
    }

    long count(IFluidHandler handler) {
        if (handler == null) return 0;
        int tanks = handler.getTanks();
        if (tanks > 4096) throw new IllegalArgumentException("Oversized fluid handler");
        long amount = 0;
        for (int i = 0; i < tanks; i++) {
            var contents = handler.getFluidInTank(i);
            if (contents.getFluid() == fluid) amount += contents.getAmount();
        }
        return amount;
    }
}
