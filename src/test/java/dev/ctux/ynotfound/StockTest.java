package dev.ctux.ynotfound;

import org.junit.jupiter.api.Test;
import net.blay09.mods.balm.api.DeferredObject;
import net.blay09.mods.cookingforblockheads.block.entity.FridgeBlockEntity;
import net.blay09.mods.cookingforblockheads.block.entity.ModBlockEntities;
import net.blay09.mods.cookingforblockheads.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.world.item.Items;
import dev.tysontheember.embersteamsandclaims.team.*;
import dev.tysontheember.embersteamsandclaims.claim.*;
import java.util.UUID;
import net.mehvahdjukaar.supplementaries.common.items.components.QuiverContent;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import static org.junit.jupiter.api.Assertions.*;

class StockTest {
    @Test void storageNamesFillOptionalPrefixesWithoutLosingLocalization() {
        var name = ChatItems.name("block.sophisticatedstorage.iron_barrel");
        var translation = assertInstanceOf(net.minecraft.network.chat.contents.TranslatableContents.class,
            name.getContents());
        assertEquals("block.sophisticatedstorage.iron_barrel", translation.getKey());
        var result = new Stock.Result();
        result.record(Component.translatableWithFallback(translation.getKey(), "%s%sIron Barrel", translation.getArgs()),
            0, "minecraft:overworld", BlockPos.ZERO, 48, 0);
        assertTrue(result.describe().contains("[Iron Barrel]: 48"));
        assertEquals(Component.translatable("block.minecraft.barrel"), ChatItems.name("block.minecraft.barrel"));
    }

    @Test void coordinatesAndOnlineNamesLinkToTheClientBeamCommand() {
        var dispatcher = new com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack>();
        InventoryBeam.register(new net.neoforged.neoforge.client.event.RegisterClientCommandsEvent(dispatcher, null));
        for (boolean fluid : List.of(false, true)) {
            var result = new Stock.Result(fluid);
            var pos = new BlockPos.MutableBlockPos(-12, -40, 57);
            result.record("Tank", "example:moon", pos, 15, 0);
            pos.set(0, 0, 0);
            result.recordPlayer("Alex", "inventory", "minecraft:overworld", pos, 3);
            result.recordPlayer("Alex", "equipment", "minecraft:overworld", pos, 2);
            pos.set(1, 2, 3);
            result.remember("Sam (offline)", 5, 60_000);
            result.remember("chunk [0, 1] (unloaded)", 1, 60_000);
            var message = result.message();
            var links = message.getSiblings().stream().filter(part -> part.getStyle().getClickEvent() != null).toList();
            assertEquals(3, links.size());
            assertTrue(message.getString().contains("[Alex]: 3" + (fluid ? " mB" : "")));
            assertTrue(message.getString().contains("[Alex]: 2"));
            for (var name : links.subList(1, 3)) {
                assertEquals("[Alex]", name.getString());
                assertTrue(name.getStyle().isUnderlined());
                var hover = name.getStyle().getHoverEvent().getValue(net.minecraft.network.chat.HoverEvent.Action.SHOW_TEXT);
                assertTrue(hover.getString().contains(name == links.get(1) ? "inventory" : "equipment"));
                assertEquals("/ynotfound:locate minecraft:overworld 0 0 0", name.getStyle().getClickEvent().getValue());
            }
            var link = links.getFirst();
            assertEquals("[Tank]", link.getString());
            assertTrue(message.getString().contains("[Tank]: 15" + (fluid ? " mB" : "")));
            assertFalse(message.getString().contains("example:moon"));
            assertNotNull(link.getStyle().getHoverEvent());
            var click = link.getStyle().getClickEvent();
            assertEquals(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND, click.getAction());
            assertEquals("/ynotfound:locate example:moon -12 -40 57", click.getValue());
            var parsed = dispatcher.parse(click.getValue().substring(1), null);
            assertFalse(parsed.getReader().canRead());
            assertNotNull(parsed.getContext().getCommand());
        }
    }

    @Test void searchesBundlesInsideStorageWithoutChangingContents() {
        var bundle = new ItemStack(Items.BUNDLE);
        var contents = new BundleContents(List.of(new ItemStack(Items.BONE, 4), new ItemStack(Items.FLINT, 11)));
        bundle.set(DataComponents.BUNDLE_CONTENTS, contents);
        var box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(bundle, new ItemStack(Items.BONE, 2))));
        var slots = new net.minecraft.world.SimpleContainer(box, new ItemStack(Items.BONE, 3));
        var bags = new Carried(SearchTarget.resolve(ResourceLocation.parse("minecraft:bone"), false));
        assertEquals(9, bags.count(slots));
        assertEquals(9, bags.count(slots));
        assertSame(contents, bundle.get(DataComponents.BUNDLE_CONTENTS));
        assertEquals(0, bags.contents(bundle, 4));
        box.set(DataComponents.LOCK, new net.minecraft.world.LockCode("key"));
        assertEquals(3, bags.count(slots));
    }

    @Test void countsAllQuiverSlots() {
        var type = net.minecraft.core.component.DataComponentType
            .<QuiverContent>builder().persistent(QuiverContent.CODEC).build();
        var arrows = QuiverContent.empty(3).toMutable();
        arrows.setStackInSlot(0, new ItemStack(Items.ARROW, 12));
        arrows.setStackInSlot(1, new ItemStack(Items.SPECTRAL_ARROW, 7));
        arrows.setStackInSlot(2, new ItemStack(Items.ARROW, 19));
        var stack = new ItemStack(Items.LEATHER);
        stack.set(type, arrows.toImmutable());
        var bags = new Carried(SearchTarget.resolve(ResourceLocation.parse("minecraft:arrow"), false), type);
        var slots = new net.neoforged.neoforge.items.ItemStackHandler(3);
        slots.setStackInSlot(1, stack);
        slots.setStackInSlot(2, new ItemStack(Items.ARROW, 4));
        assertEquals(35, bags.count(slots, 1));
        assertEquals(19, stack.get(type).getStackInSlot(2).getCount());
    }

    @Test void searchesOnlyLocalFridgeSlots() {
        var id = ResourceLocation.parse("cookingforblockheads:fridge");
        var previous = ModBlockEntities.fridge;
        var open = ModSounds.fridgeOpen;
        var close = ModSounds.fridgeClose;
        try {
            // Bootstrap freezes the registry. Borrow a valid type/state pair without invoking its factory.
            @SuppressWarnings("unchecked")
            var type = (BlockEntityType<FridgeBlockEntity>) (BlockEntityType<?>) BlockEntityType.BARREL;
            ModBlockEntities.fridge = DeferredObject.of(id, type);
            ModSounds.fridgeOpen = DeferredObject.of(id, SoundEvents.BARREL_OPEN);
            ModSounds.fridgeClose = DeferredObject.of(id, SoundEvents.BARREL_CLOSE);
            var fridge = new FridgeBlockEntity(BlockPos.ZERO, Blocks.BARREL.defaultBlockState());
            var slots = fridge.getContainer();
            slots.setItem(0, new ItemStack(Items.APPLE, 3));
            slots.setItem(1, new ItemStack(Items.BREAD, 2));
            slots.setItem(26, new ItemStack(Items.APPLE, 48));
            var target = SearchTarget.resolve(ResourceLocation.parse("minecraft:apple"), false);
            assertEquals(51, ClaimScan.read(fridge, id, new Carried(target)));
            assertEquals(0, ClaimScan.read(fridge, id,
                new Carried(target, Sources.defaults().without(Sources.Kind.KITCHEN))));
            assertEquals(0, ClaimScan.read(fridge, net.minecraft.resources.ResourceLocation.parse("other:fridge"), new Carried(target)));
            assertEquals(48, slots.getItem(26).getCount());
        } finally {
            ModBlockEntities.fridge = previous;
            ModSounds.fridgeOpen = open;
            ModSounds.fridgeClose = close;
        }
    }

    @Test void countsOnlyOnceAndKeepsPlacedBlocksSeparate() {
        var result = new Stock.Result();
        result.record("chest", 64, 0);
        result.record("chest", 64, 0);
        result.record("Alex", 2, 0);
        result.record("machine", 0, 1);
        assertTrue(result.describe().contains("66 stored"));
        assertTrue(result.describe().contains("1 placed"));
        assertTrue(new Stock.Result().describe().contains("No matches in checked sources"));
    }

    @Test void historicalMatchesNeverInflateCurrentStock() {
        var result = new Stock.Result();
        result.record("Chest", 4, 0);
        result.remember("Offline player", 64, 120000);
        assertTrue(result.describe().contains("4 stored"));
        assertTrue(result.describe().contains("Last seen"));
        assertTrue(result.describe().contains("2m ago"));
        assertFalse(result.describe().contains("68 stored"));
    }

    @Test void snapshotsRoundTripAndNeverCrossClaimKeys() {
        var history = new LastSeen();
        history.store("party-a/chunk/diamond", 47);
        var data = history.save(new net.minecraft.nbt.CompoundTag(), null);
        var restored = LastSeen.FACTORY.deserializer().apply(data, null);
        var result = new Stock.Result();
        restored.unloaded("party-b/chunk/diamond", "Mine", result);
        assertFalse(result.describe().contains("47"));
        restored.unloaded("party-a/chunk/diamond", "Mine", result);
        assertTrue(result.describe().contains("47"));
        restored.store("party-a/chunk/diamond", 0);
        result = new Stock.Result();
        restored.unloaded("party-a/chunk/diamond", "Mine", result);
        assertFalse(result.describe().contains("47"));
    }

    @org.junit.jupiter.api.BeforeAll static void bootstrap() { TestBootstrap.start(); }

    @Test void iconAndNameShareTheItemTooltip() {
        var link = ChatItems.link(Component.literal("Diamond"), new ItemStack(Items.DIAMOND));
        assertEquals("\uE000Diamond", link.getString());
        assertEquals(ChatItems.FONT, link.getSiblings().getFirst().getStyle().getFont());
        for (var part : link.getSiblings())
            assertSame(Items.DIAMOND, part.getStyle().getHoverEvent()
                .getValue(HoverEvent.Action.SHOW_ITEM).getItemStack().getItem());
    }

    @Test void readsVanillaInventoryWithoutMovingStacks() {
        var diamond = net.minecraft.world.item.Items.DIAMOND;
        var inventory = new net.minecraft.world.SimpleContainer(
            new net.minecraft.world.item.ItemStack(diamond, 12),
            new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COAL, 55),
            new net.minecraft.world.item.ItemStack(diamond, 34));
        assertEquals(46, ClaimScan.count(inventory, SearchTarget.resolve(ResourceLocation.parse("minecraft:diamond"), false)));
        assertEquals(12, inventory.getItem(0).getCount());
        assertEquals(34, inventory.getItem(2).getCount());
    }

    @Test void requestRoundTrips() {
        for (boolean fluid : List.of(false, true)) {
            var packet = new SearchRequest(ResourceLocation.parse(fluid ? "minecraft:water" : "minecraft:diamond"), fluid);
            var buffer = io.netty.buffer.Unpooled.buffer();
            try {
                SearchRequest.CODEC.encode(buffer, packet);
                assertEquals(packet, SearchRequest.CODEC.decode(buffer));
                assertFalse(buffer.isReadable());
            } finally {
                buffer.release();
            }
        }
    }

    @Test void hoverCreatesTypedEmiRequests() {
        var item = new dev.emi.emi.api.stack.ItemEmiStack(net.minecraft.world.item.Items.DIAMOND.getDefaultInstance());
        var fluid = new dev.emi.emi.api.stack.FluidEmiStack(Fluids.WATER);
        var list = new dev.emi.emi.api.stack.ListEmiIngredient(java.util.List.of(item, fluid), 1);
        assertEquals(new SearchRequest(ResourceLocation.parse("minecraft:diamond"), false), HoverSearch.request(HoverSearch.Emi.key(list, 0)));
        assertEquals(new SearchRequest(ResourceLocation.parse("minecraft:water"), true), HoverSearch.request(HoverSearch.Emi.key(list, 1000)));
        assertNull(HoverSearch.request(HoverSearch.Emi.key(dev.emi.emi.api.stack.EmiStack.EMPTY, 0)));
        assertNull(HoverSearch.request("unrecognized"));
    }

    @Test void distinguishesFluidIdsAndRejectsUnknownTargets() {
        var waterId = ResourceLocation.parse("minecraft:water");
        var water = SearchTarget.resolve(waterId, true);
        assertSame(Fluids.WATER, water.fluid());
        assertEquals("fluid/minecraft:water", water.key());
        assertNull(SearchTarget.resolve(waterId, false));
        assertNull(SearchTarget.resolve(ResourceLocation.parse("minecraft:diamond"), true));
        assertNull(SearchTarget.resolve(ResourceLocation.parse("unknown:missing"), false));
        assertNull(SearchTarget.resolve(ResourceLocation.parse("unknown:missing"), true));
    }

    @Test void countsOnlyMatchingFluidWithoutDrainingAndLabelsHistory() {
        var target = SearchTarget.resolve(ResourceLocation.parse("minecraft:water"), true);
        var tank = new FluidTank(4000);
        tank.setFluid(new FluidStack(Fluids.WATER, 1750));
        assertEquals(1750, target.count(tank));
        assertEquals(1750, tank.getFluidAmount());
        tank.setFluid(new FluidStack(Fluids.LAVA, 3000));
        assertEquals(0, target.count(tank));
        var result = new Stock.Result(true);
        result.record("tank", 1750, 0);
        result.record("cell", 500, 0);
        result.remember("old", 3000, 1000);
        assertTrue(result.describe().startsWith("2250 mB stored"));
        assertTrue(result.describe().contains("[tank]: 1750 mB"));
        assertTrue(result.describe().contains("old 3000 mB"));
        assertFalse(result.describe().contains("placed"));
    }

    @Test void onlyOwnAccessibleUnleasedClaimsAreSearchable() {
        var owner = UUID.randomUUID();
        var team = Team.create(UUID.randomUUID(), "Test", owner, 0, 1L, false);
        team.put(owner, Rank.OWNER);
        var teams = new TeamStore();
        teams.add(team);
        assertEquals(team, teams.party(owner));
        var claim = new Claim(team.id(), owner, 1L, false);
        var rules = dev.tysontheember.embersteamsandclaims.config.Rules.DEFAULT;
        assertTrue(EmberAccess.permitted(teams, rules, owner, team.id(), claim));
        assertFalse(EmberAccess.permitted(teams, rules, UUID.randomUUID(), team.id(), claim));
        assertFalse(EmberAccess.permitted(teams, rules, owner, UUID.randomUUID(), claim));
        assertFalse(EmberAccess.permitted(teams, rules, owner, team.id(),
            claim.withTenant(UUID.randomUUID(), Long.MAX_VALUE)));
    }
}
