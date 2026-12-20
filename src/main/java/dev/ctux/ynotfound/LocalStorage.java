package dev.ctux.ynotfound;

import java.util.*;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import static dev.ctux.ynotfound.OptionalApi.call;
import static dev.ctux.ynotfound.Sources.Kind.*;

final class LocalStorage {
    static long count(BlockEntity entity, String mod, String path, Carried bags, boolean known) {
        var level = entity.getLevel();
        boolean fluid = bags.target.fluid() != null;
        if (mod.equals("create")) {
            if (path.equals("item_vault")) return bags.count((IItemHandler) call(entity, "getInventoryOfBlock"), 0);
            if (path.equals("fluid_tank")) return fluid && (boolean) call(entity, "isController")
                ? bags.target.count((IFluidHandler) call(entity, "getTankInventory")) : 0;
        }
        if (mod.equals("mekanism")) return path.equals("qio_drive_array") ? drives(entity, bags) : mekanism(entity, bags);
        if (mod.equals("immersiveengineering") && path.contains("toolbox"))
            return bags.stacks((List<?>) call(entity, "getInventory"), 0);
        // Select a single view. Never add a Container to its wrapper or probe all six sides.
        if (entity instanceof Container container && (known || bags.sources.has(GENERIC)))
            return bags.count(container);
        if (level == null) return 0;
        if (fluid && (known || bags.sources.has(TANKS))) {
            var handler = level.getCapability(Capabilities.FluidHandler.BLOCK,
                entity.getBlockPos(), entity.getBlockState(), entity, null);
            if (handler != null) return bags.target.count(handler);
        }
        if (!known && !bags.sources.has(ITEMS)) return 0;
        var slots = level.getCapability(Capabilities.ItemHandler.BLOCK,
            entity.getBlockPos(), entity.getBlockState(), entity, null);
        return slots == null ? 0 : bags.count(slots, 0);
    }

    // Ask only for drives physically installed here, never the entire frequency.
    private static long drives(BlockEntity entity, Carried bags) {
        Object frequency = call(entity, "getQIOFrequency");
        if (frequency == null || !Objects.equals(bags.requester, call(frequency, "getOwner"))) return 0;
        try {
            String pkg = "mekanism.common.content.qio.";
            Class<?> key = Class.forName(pkg + "QIODriveData$QIODriveKey");
            var constructor = key.getConstructor(Class.forName(pkg + "IQIODriveHolder"), int.class);
            int slots = ((List<?>) call(entity, "getDriveSlots")).size();
            long total = 0;
            for (int i = 0; i < slots; i++) {
                Object drive = call(frequency, "getDriveData", key, constructor.newInstance(entity, i));
                if (drive == null || !bags.firstChannel(drive)) continue;
                var items = (Map<?, ?>) call(drive, "getItemMap");
                for (var entry : items.entrySet()) {
                    var stack = (ItemStack) call(entry.getKey(), "getInternalStack");
                    if (stack.is(bags.target.item())) total += (long) entry.getValue();
                }
            }
            return total;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unsupported QIO drive API", e);
        }
    }

    private static long mekanism(BlockEntity entity, Carried bags) {
        if ((boolean) call(entity, "hasSecurity") && !call(call(entity, "getSecurity"), "getMode").toString()
            .equalsIgnoreCase("public")) return 0;
        boolean fluid = bags.target.fluid() != null;
        var slots = (List<?>) call(entity, fluid ? "getFluidTanks" : "getInventorySlots", Direction.class, null);
        long total = 0;
        for (Object slot : slots) {
            if (fluid) {
                var stack = (FluidStack) call(slot, "getFluid");
                if (stack.getFluid() == bags.target.fluid()) total += stack.getAmount();
            } else {
                total += bags.countStack((ItemStack) call(slot, "getStack"), 0);
            }
        }
        return total;
    }
}
