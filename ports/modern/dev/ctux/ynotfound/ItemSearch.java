package dev.ctux.ynotfound;

import static dev.ctux.ynotfound.PortConfig.Source.*;
import com.mojang.brigadier.CommandDispatcher;

import net.minecraft.commands.*;
import static dev.ctux.ynotfound.Storage.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.*;

public final class ItemSearch {
    private final PortConfig config;
    private final InventorySearch search;

    public ItemSearch(PortConfig config) {
        this.config = config;
        search = new InventorySearch(config);
    }

    public void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("ynotfound")
            .then(Commands.argument("item", argument()).executes(context -> {
                var player = context.getSource().getPlayerOrException();
                var item = resolve(context);

                if (item == null || item == Items.AIR) return 0;
                long now = System.nanoTime() / 1_000_000L;
                if (!search.accept(player.getUUID(), now)) {
                    reply(player, literal("[Y Not Found] Please wait 2 seconds."));
                    return 0;
                }
                String locations = search.locations(
                    i -> slotCount(player.getInventory(), item, i),
                    i -> slotCount(player.getEnderChestInventory(), item, i));
                reply(player, literal("[Y Not Found] ").append(item.getDefaultInstance().getHoverName())
                    .append(" — " + locations));
                var scan = new Scan(player, item);
                if (!TeamSearch.search(player, scan)) scan.nearby();
                return 1;
            })));
    }

    private static int slotCount(Container container, Item item, int slot) {
        if (slot >= container.getContainerSize()) return 0;
        var stack = container.getItem(slot);
        return stack.is(item) ? stack.getCount() : 0;
    }

    final class Scan {
        private final ServerPlayer player;
        private final Item item;
        private int remaining = 512;
        private int shown;

        Scan(ServerPlayer player, Item item) {
            this.player = player;
            this.item = item;
        }

        boolean enabled(PortConfig.Source source) { return config.has(source); }

        void member(ServerPlayer member) {
            String locations = search.locations(
                i -> slotCount(member.getInventory(), item, i),
                i -> slotCount(member.getEnderChestInventory(), item, i));
            if (!locations.equals(InventorySearch.EMPTY))
                reply(player, literal("• ").append(member.getName()).append(" — " + locations));
        }

        void partial() { reply(player, literal("[Y Not Found] Partial storage scan.")); }

        void nearby() {
            var server = level(player).getServer();
            if (server == null || !server.isSingleplayerOwner(owner(player)) || server.isPublished()) return;
            int cx = player.blockPosition().getX() >> 4, cz = player.blockPosition().getZ() >> 4;
            for (int x = cx - 1; x <= cx + 1; x++)
                for (int z = cz - 1; z <= cz + 1; z++)
                    if (!chunk(level(player), x, z, () -> !server.isPublished())) return;
        }

        boolean chunk(ServerLevel world, int x, int z, java.util.function.BooleanSupplier allowed) {
            var chunk = world.getChunkSource().getChunkNow(x, z);
            if (chunk == null) return true;
            for (var block : chunk.getBlockEntities().values()) {
                if (--remaining < 0) { partial(); return false; }
                var type = block.getClass();
                if (!(type == ChestBlockEntity.class && config.has(CHEST)
                    || type == TrappedChestBlockEntity.class && config.has(CHEST)
                    || type == BarrelBlockEntity.class && config.has(BARREL)
                    || type == ShulkerBoxBlockEntity.class && config.has(SHULKER))) continue;
                if (!(block instanceof RandomizableContainerBlockEntity box) || box.isRemoved()) continue;
                if (!allowed.getAsBoolean()) return false;
                var tag = Storage.metadata(box, player);
                if (tag.contains("LootTable") || tag.contains("Lock") || tag.contains("lock")) continue;
                long amount = 0;
                for (int i = 0; i < box.getContainerSize(); i++) amount += slotCount(box, item, i);
                if (amount > 0 && allowed.getAsBoolean()) {
                    String dimension = world == level(player) ? "" : world.dimension() + " ";
                    reply(player, literal("• " + dimension + box.getBlockPos().toShortString() + " ×" + amount));
                    if (++shown == 6) { partial(); return false; }
                }
            }
            return true;
        }
    }
}
