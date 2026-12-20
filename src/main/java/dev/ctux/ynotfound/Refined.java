package dev.ctux.ynotfound;

import java.util.*;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import static dev.ctux.ynotfound.OptionalApi.*;

// Refined Storage 2. Read the physical storage reference, never the network graph.
final class Refined {
    private static final String COMMON = "com.refinedmods.refinedstorage.common.";

    static long count(BlockEntity entity, String path, Carried bags) {
        var api = field(COMMON + "api.RefinedStorageApi", "INSTANCE");
        var repository = call(api, "getStorageRepository", Level.class, entity.getLevel());
        if (!path.equals("disk_drive")) return stored(repository, (UUID) call(entity, "getStorageId"), bags);
        var disks = (Container) call(entity, "getDiskInventory");
        var components = field(COMMON + "content.DataComponents", "INSTANCE");
        var ref = (DataComponentType<?>) call(components, "getStorageReference");
        long total = 0;
        for (int i = 0; i < disks.getContainerSize(); i++)
            total += stored(repository, (UUID) disks.getItem(i).get(ref), bags);
        return total;
    }

    private static long stored(Object repository, UUID id, Carried bags) {
        if (!bags.first("refinedstorage", id)) return 0;
        var storage = (Optional<?>) call(repository, "get", UUID.class, id);
        if (storage.isEmpty()) return 0;
        long total = 0;
        for (Object entry : (Collection<?>) call(storage.get(), "getAll")) {
            Object key = call(entry, "resource");
            String name = key.getClass().getSimpleName();
            if ((name.equals("ItemResource") && call(key, "item") == bags.target.item())
                || (name.equals("FluidResource") && call(key, "fluid") == bags.target.fluid()))
                total += (long) call(entry, "amount");
        }
        return total;
    }
}
