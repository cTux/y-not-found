package dev.ctux.ynotfound;

import codechicken.enderstorage.api.Frequency;
import codechicken.enderstorage.manager.EnderStorageManager;
import codechicken.enderstorage.storage.EnderItemStorage;
import codechicken.enderstorage.storage.EnderLiquidStorage;
import codechicken.enderstorage.tile.TileFrequencyOwner;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

final class Channels {
    private static boolean allowed(Frequency frequency, Carried bags) {
        return frequency.owner().isEmpty() || frequency.owner().get().equals(bags.requester);
    }

    static long block(BlockEntity entity, Carried bags) {
        if (!(entity instanceof TileFrequencyOwner tile) || !allowed(tile.getFrequency(), bags)) return 0;
        var storage = tile.getStorage();
        if (!bags.firstChannel(storage)) return 0;
        if (storage instanceof EnderItemStorage chest) return bags.count(chest);
        if (storage instanceof EnderLiquidStorage tank && bags.target.fluid() != null) return bags.target.count(tank);
        return 0;
    }

    static long pouch(ItemStack stack, Carried bags, int depth) {
        var frequency = Frequency.readFromStack(stack);
        if (!allowed(frequency, bags)) return 0;
        var chest = EnderStorageManager.instance(false).getStorage(frequency, EnderItemStorage.TYPE);
        return bags.firstChannel(chest) ? bags.count(chest, depth) : 0;
    }
}
