package dev.ctux.ynotfound;

import java.util.*;
import dev.ctux.ynotfound.api.ClaimAccess;
import dev.ctux.ynotfound.Integrations.Counter;
import static dev.ctux.ynotfound.Sources.Kind.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.phys.AABB;

final class ClaimScan {
    private final LevelChunk chunk;
    private final Carried bags;
    private final SearchTarget target;
    private final Stock.Result result;
    private final Iterator<BlockPos> positions;
    private final String dimension;
    private Iterator<Entity> vehicles;
    private final PlacedScan placed;
    int skipped;
    long total;

    private final java.util.function.Predicate<BlockPos> boundary;

    ClaimScan(LevelChunk chunk, Carried bags, Stock.Result result, ClaimAccess access, ClaimAccess.Area area) {
        this.boundary = access instanceof ClaimAccess.Regional region ? pos -> region.contains(area, pos) : null;
        this.chunk = chunk;
        this.bags = bags;
        this.target = bags.target;
        this.result = result;
        this.positions = List.copyOf(chunk.getBlockEntities().keySet()).iterator();
        this.dimension = chunk.getLevel().dimension().location().toString();
        this.placed = bags.sources.has(PLACED) && target.item() instanceof BlockItem block
            ? new PlacedScan(block.getBlock(), boundary) : null;
    }

    boolean advance() {
        var pos = chunk.getPos();
        if (chunk.getLevel().getChunkSource().getChunkNow(pos.x, pos.z) != chunk) {
            skipped++;
            return true;
        }
        if (positions.hasNext()) {
            var position = positions.next();
            if (boundary != null && !boundary.test(position)) return false;
            var entity = chunk.getBlockEntities().get(position);
            if (entity == null || entity.isRemoved()) return false;
            try {
                var block = BuiltInRegistries.BLOCK.getKey(entity.getBlockState().getBlock());
                long stored = read(entity, block, bags);
                total += stored;
                if (stored > 0) {
                    var type = entity.getBlockState().getBlock();
                    var label = block.getNamespace().equals("sophisticatedstorage")
                        ? ChatItems.name(type.getDescriptionId()) : type.getName();
                    result.record(label, 0, dimension, entity.getBlockPos(), stored, 0);
                }
            } catch (RuntimeException | LinkageError failure) {
                skipped++;
            }
            return false;
        }
        if (bags.sources.has(VEHICLES) || bags.sources.has(ANIMALS)) {
            if (vehicles == null) {
                var level = chunk.getLevel();
                var box = new AABB(pos.getMinBlockX(), level.getMinBuildHeight(), pos.getMinBlockZ(),
                    pos.getMinBlockX() + 16, level.getMaxBuildHeight(), pos.getMinBlockZ() + 16);
                vehicles = level.getEntities((Entity) null, box,
                    e -> e instanceof ContainerEntity || e instanceof AbstractChestedHorse).iterator();
            }
            if (vehicles.hasNext()) {
                var entity = vehicles.next();
                if (entity.isRemoved() || entity.level() != chunk.getLevel() || !entity.chunkPosition().equals(pos)
                    || (boundary != null && !boundary.test(entity.blockPosition()))) return false;
                try {
                    long n = mobile(entity);
                    if (n > 0) result.record(entity.getType().getDescription(), entity.getId(),
                        dimension, entity.blockPosition(), n, 0);
                } catch (RuntimeException | LinkageError unavailable) {
                    skipped++;
                }
                return false;
            }
        }
        return placed == null || placed.advance(chunk.getSections(), pos, chunk.getSectionYFromSectionIndex(0) << 4, dimension, result);
    }

    // Mobile inventory is never added to the historical chunk total.
    private long mobile(Entity entity) {
        if (!BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getNamespace().equals("minecraft")) return 0;
        if (entity instanceof ContainerEntity vehicle && bags.sources.has(VEHICLES)
            && vehicle.getLootTable() == null && bags.first("vehicle", entity.getUUID()))
            return bags.count(vehicle);
        if (entity instanceof AbstractChestedHorse horse && bags.sources.has(ANIMALS) && horse.hasChest()
            && bags.requester != null && bags.requester.equals(horse.getOwnerUUID())
            && bags.first("animal", entity.getUUID())) return bags.count(horse.getInventory());
        return 0;
    }

    static long read(BlockEntity entity, ResourceLocation id, Carried bags) {
        String namespace = id.getNamespace();
        var custom = bags.integrations.customBlock(id);
        if (!bags.sources.block(namespace, id.getPath(), bags.target.fluid() != null, custom != null)) return 0;
        if (entity instanceof RandomizableContainer loot && loot.getLootTable() != null) {
            bags.skipped++;
            return 0;
        }
        // Read individual halves directly. A combined capability can expose another claim.
        if (entity instanceof BaseContainerBlockEntity && entity.collectComponents().has(DataComponents.LOCK)) return 0;
        if (namespace.equals("minecraft")) return entity instanceof Container container ? bags.count(container) : 0;
        var reader = custom != null ? custom : bags.integrations.defaultBlock(namespace);
        return reader == null ? LocalStorage.count(entity, namespace, id.getPath(), bags, false)
            : Integrations.checked(reader.count(entity, new Carried.View(bags, 0)));
    }

    static void registerDefaults(Map<String, Counter<BlockEntity>> readers) {
        readers.put("enderstorage", (entity, view) -> Channels.block(entity, view.bags()));
        readers.put("bankstorage", (entity, view) -> view.count((ItemStack) OptionalApi.call(entity, "getBank")));
        readers.put("tankstorage", (entity, view) -> view.count((ItemStack) OptionalApi.call(entity, "getTank")));
        readers.put("toms_storage", (entity, view) -> view.count(switch (path(entity)) {
            case "filing_cabinet" -> (Container) OptionalApi.call(entity, "getInv");
            case "crafting_terminal" -> (Container) OptionalApi.call(entity, "getCraftingInv");
            default -> (Container) entity;
        }));
        readers.put("refinedstorage", (entity, view) -> Refined.count(entity, path(entity), view.bags()));
        readers.put("ae2", (entity, view) -> Cells.count(entity, view.bags()));
        readers.put("cookingforblockheads", (entity, view) -> Kitchen.count(entity, view.bags()));
        readers.put("sophisticatedbackpacks", (entity, view) ->
            entity instanceof net.p3pp3rf1y.sophisticatedbackpacks.backpack.BackpackBlockEntity backpack
                ? view.bags().contents(backpack.getBackpackWrapper().getBackpack(), 0) : 0);
        readers.put("sophisticatedstorage", (entity, view) -> Storage.count(entity, view.bags()));
        for (var mod : List.of("modern_industrialization", "extendedindustrialization", "extended_industrialization"))
            readers.put(mod, (entity, view) -> Machines.count(entity, view.bags().target));
        readers.put("occultism", (entity, view) ->
            view.bags().stacks((List<?>) OptionalApi.call(entity, "getStacks"), 0));
        readers.put("rftoolsstorage", (entity, view) ->
            view.count((net.neoforged.neoforge.items.IItemHandler) OptionalApi.call(entity, "getItems")));
        for (var mod : List.of("ars_nouveau", "productivebees", "actuallyadditions", "integrateddynamics", "botania",
                "functionalstorage", "storagedrawers", "ironchest", "ironchests", "travelersbackpack",
                "farmersdelight", "supplementaries", "immersiveengineering", "oritech", "industrialforegoing",
                "create", "mekanism"))
            readers.put(mod, (entity, view) -> LocalStorage.count(entity, mod, path(entity), view.bags(), true));
    }

    private static String path(BlockEntity entity) {
        return BuiltInRegistries.BLOCK.getKey(entity.getBlockState().getBlock()).getPath();
    }

    static long count(Container container, SearchTarget target) {
        long n = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            n += target.count(stack);
        }
        return n;
    }

    private static final class Kitchen {
        static long count(BlockEntity entity, Carried bags) {
            var target = bags.target;
            // Each fridge owns 27 slots. The combined menu and kitchen network overlap other blocks.
            if (entity instanceof net.blay09.mods.balm.api.container.BalmContainerProvider provider) {
                var slots = provider.getContainer();
                return slots == null ? 0 : bags.count(slots);
            }
            if (entity instanceof net.blay09.mods.cookingforblockheads.block.entity.ToasterBlockEntity toaster)
                return bags.count(toaster.getContainer());
            if (target.fluid() != null
                && entity instanceof net.blay09.mods.cookingforblockheads.block.entity.MilkJarBlockEntity jar) {
                var tank = jar.getFluidTank();
                if (tank.getFluid() == target.fluid()) return tank.getAmount();
            }
            return 0;
        }
    }

    private static final class Machines {
        static long count(BlockEntity entity, SearchTarget target) {
            if (!(entity instanceof aztech.modern_industrialization.machines.MachineBlockEntity machine)) return 0;
            long n = 0;
            if (target.fluid() != null) {
                if (machine instanceof aztech.modern_industrialization.api.machine.holder.FluidStorageComponentHolder tank) {
                    var storage = tank.getFluidStorageComponent();
                    if (storage.getVariant().getFluid() == target.fluid()) return storage.getAmount();
                }
                for (var slot : machine.getInventory().getFluidStacks())
                    if (slot.getVariant().getFluid() == target.fluid()) n += slot.getAmount();
                return n;
            }
            for (var slot : machine.getInventory().getItemStacks())
                if (slot.getResource().getItem() == target.item()) n += slot.getAmount();
            return n;
        }
    }

    private static final class Storage {
        static long count(BlockEntity entity, Carried bags) {
            if (!(entity instanceof net.p3pp3rf1y.sophisticatedstorage.block.StorageBlockEntity storage)
                || storage.isLinkedStorage() || storage.isLocked()) return 0;
            if (entity instanceof net.p3pp3rf1y.sophisticatedstorage.block.ChestBlockEntity chest
                && !chest.isMainChest()) return 0;
            return bags.count(storage.getStorageWrapper().getInventoryHandler(), 0);
        }
    }

    private static final class Cells {
        static long count(BlockEntity entity, Carried bags) {
            var target = bags.target;
            if (!(entity instanceof appeng.api.implementations.blockentities.IChestOrDrive drive)) return 0;
            long n = 0;
            for (int i = 0; i < drive.getCellCount(); i++) {
                var cell = drive.getOriginalCellInventory(i);
                if (cell == null || drive.getCellItem(i) == null) continue;
                var cellId = BuiltInRegistries.ITEM.getKey(drive.getCellItem(i));
                boolean mega = cellId.getNamespace().equals("megacells");
                if (!bags.sources.has(mega ? MEGA : AE)) continue;
                if (!(cell instanceof appeng.me.cells.BasicCellInventory)
                    && !(mega && cell.getClass().getSimpleName().equals("BulkCellInventory"))) continue;
                for (var entry : cell.getAvailableStacks()) {
                    if (entry.getKey() instanceof appeng.api.stacks.AEFluidKey fluid && fluid.getFluid() == target.fluid())
                        n += entry.getLongValue();
                    if (entry.getKey() instanceof appeng.api.stacks.AEItemKey key && key.getItem() == target.item())
                        n += entry.getLongValue();
                }
            }
            return n;
        }
    }
}
