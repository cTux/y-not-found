package dev.ctux.ynotfound;

import net.minecraft.world.item.ItemStack;
import net.natte.bankstorage.BankStorage;
import net.natte.bankstorage.state.BankStateManager;
import net.natte.tankstorage.TankStorage;
import net.natte.tankstorage.state.TankStateManager;
import com.tiviacz.travelertoolbelt.item.ToolBeltItem;
import com.tiviacz.travelertoolbelt.toolbelt.ToolBeltWrapper;

final class Portable {
    static long bank(ItemStack stack, Carried bags, int depth) {
        var id = stack.get(BankStorage.UUIDComponentType);
        if (!bags.first("bankstorage", id)) return 0;
        var storage = BankStateManager.getState().get(id);
        return storage == null ? 0 : bags.stacks(storage.getItems(), depth);
    }

    static long tank(ItemStack stack, Carried bags) {
        if (bags.target.fluid() == null) return 0;
        var id = stack.get(TankStorage.UUIDComponentType);
        if (!bags.first("tankstorage", id)) return 0;
        var storage = TankStateManager.getState().get(id);
        if (storage == null) return 0;
        long n = 0;
        for (var slot : storage.getFluidSlots())
            if (slot.fluidVariant().getFluid() == bags.target.fluid()) n += slot.amount();
        return n;
    }

    static long belt(ItemStack stack, Carried bags, int depth) {
        if (!(stack.getItem() instanceof ToolBeltItem)) return 0;
        return bags.stacks(ToolBeltWrapper.fromStack(stack.copy()).getBeltContents(), depth);
    }
}
