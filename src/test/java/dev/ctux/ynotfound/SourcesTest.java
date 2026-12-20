package dev.ctux.ynotfound;

import org.junit.jupiter.api.Test;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SourcesTest {
    static { TestBootstrap.start(); }
    @Test void disabledBundlesLeaveLooseAndShulkerItemsSearchable() {
        var bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(new ItemStack(Items.BONE, 7))));
        var box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(bundle, new ItemStack(Items.BONE, 2))));
        var slots = new net.minecraft.world.SimpleContainer(box, new ItemStack(Items.BONE, 3));
        var target = SearchTarget.resolve(net.minecraft.resources.ResourceLocation.parse("minecraft:bone"), false);
        assertEquals(5, new Carried(target, Sources.defaults().without(Sources.Kind.BUNDLES)).count(slots));
        assertEquals(3, new Carried(target, Sources.defaults().without(Sources.Kind.SHULKERS)).count(slots));
    }
    @Test void equipmentAndHistoryRespectSlotPolicy() {
        var sources = Sources.defaults().without(Sources.Kind.ARMOR);
        assertTrue(sources.slot(35));
        assertFalse(sources.slot(36));
        assertFalse(sources.slot(39));
        assertTrue(sources.slot(40));
        assertNotEquals(sources.historyKey(), Sources.defaults().historyKey());
    }
    @Test void genericReadersCannotReenableDisabledModsOrNetworkEndpoints() {
        var all = java.util.EnumSet.allOf(Sources.Kind.class);
        all.remove(Sources.Kind.FARMERS);
        var settings = new Sources(all, 4);
        assertFalse(settings.block("farmersdelight", "oak_cabinet", false));
        assertFalse(settings.block("functionalstorage", "storage_controller", false));
        assertFalse(settings.block("refinedstorage", "external_storage", false));
        assertTrue(settings.block("refinedstorage", "disk_drive", false));
        assertFalse(settings.block("lootr", "lootr_chest", false));
        assertFalse(settings.block("minecraft", "ender_chest", false));
        assertTrue(settings.block("minecraft", "barrel", false));
    }
    @Test void ordinaryStorageWorksWithNoMods() {
        if (Boolean.getBoolean("storage.none")) {
            for (String name : List.of("net.mehvahdjukaar.supplementaries.common.items.components.QuiverContent",
                    "dev.tysontheember.embersteamsandclaims.team.Team", "top.theillusivec4.curios.api.CuriosApi"))
                assertThrows(ClassNotFoundException.class, () -> Class.forName(name));
        }
        PartySearch.class.getDeclaredMethods();
        ClaimScan.class.getDeclaredMethods();
        var target = SearchTarget.resolve(net.minecraft.resources.ResourceLocation.parse("minecraft:bone"), false);
        var bags = new Carried(target);
        assertEquals(6, bags.count(new net.minecraft.world.SimpleContainer(new ItemStack(Items.BONE, 6))));
        var id = java.util.UUID.randomUUID();
        assertTrue(bags.first("bankstorage", id));
        assertFalse(bags.first("bankstorage", id));
        assertTrue(bags.first("tankstorage", id));
    }
    @Test void physicalStorageOnlyAndPrivateNetworksDefaultOff() {
        var defaults = Sources.defaults();
        assertTrue(defaults.block("occultism", "storage_controller", false));
        assertFalse(defaults.block("occultism", "storage_controller_base", false));
        assertTrue(defaults.block("rftoolsstorage", "modular_storage", false));
        assertFalse(defaults.block("rftoolsstorage", "storage_scanner", false));
        assertFalse(defaults.block("mekanism", "qio_drive_array", false));
        assertFalse(defaults.block("enderstorage", "ender_tank", true));
        assertFalse(defaults.block("unrecognized", "chest", false));
        assertTrue(defaults.block("ars_nouveau", "repository", false));
        assertFalse(defaults.block("ars_nouveau", "storage_lectern", false));
    }
    @Test void realConfigCanDisableEverySourceAndLimitDepth() throws Exception {
        var config = com.electronwill.nightconfig.core.CommentedConfig.inMemory();
        Sources.SPEC.correct(config);
        assertTrue(Sources.SPEC.isCorrect(config));
        assertEquals(Boolean.TRUE, config.get("networks.tomsSimpleStorage"));
        for (var kind : Sources.Kind.values()) {
            assertEquals(Boolean.valueOf(kind.initial), config.get(kind.path));
            config.set(kind.path, false);
        }
        config.set("advanced.maxNestingDepth", 1);
        try {
            var ctor = Class.forName("net.neoforged.fml.config.LoadedConfig")
                .getDeclaredConstructor(com.electronwill.nightconfig.core.CommentedConfig.class,
                    java.nio.file.Path.class, net.neoforged.fml.config.ModConfig.class);
            ctor.setAccessible(true);
            Sources.SPEC.acceptConfig((net.neoforged.fml.config.IConfigSpec.ILoadedConfig)
                ctor.newInstance(config, null, null));
            var settings = Sources.current();
            assertTrue(settings.enabled().isEmpty());
            assertEquals(1, settings.depth());
            assertFalse(settings.block("minecraft", "chest", false));
            assertFalse(settings.block("toms_storage", "filing_cabinet", false));
        } finally {
            Sources.SPEC.acceptConfig(null);
        }
    }
    @Test void genericContainerIsOptInAndDoesNotBypassDisabledReaders() {
        var barrel = new net.minecraft.world.level.block.entity.BarrelBlockEntity(
            net.minecraft.core.BlockPos.ZERO, net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState());
        barrel.setItem(2, new ItemStack(Items.BONE, 17));
        var target = SearchTarget.resolve(net.minecraft.resources.ResourceLocation.parse("minecraft:bone"), false);
        assertEquals(0, ClaimScan.read(barrel, net.minecraft.resources.ResourceLocation.parse("example:box"), new Carried(target)));
        var sources = new Sources(java.util.Set.of(Sources.Kind.GENERIC), 4);
        var bags = new Carried(target, sources);
        assertEquals(17, ClaimScan.read(barrel, net.minecraft.resources.ResourceLocation.parse("example:box"), bags));
        assertEquals(0, ClaimScan.read(barrel, net.minecraft.resources.ResourceLocation.parse("farmersdelight:oak_cabinet"), bags));
        assertEquals(0, ClaimScan.read(barrel, net.minecraft.resources.ResourceLocation.parse("example:storage_proxy"), bags));
        assertEquals(17, barrel.getItem(2).getCount());
    }

    @Test void nestedDepthAndDisablingContentsPreserveTheBagItem() {
        var bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(new ItemStack(Items.BONE, 7))));
        var slots = new net.minecraft.world.SimpleContainer(bundle);
        var target = SearchTarget.resolve(net.minecraft.resources.ResourceLocation.parse("minecraft:bone"), false);
        assertEquals(0, new Carried(target, new Sources(Sources.defaults().enabled(), 0)).count(slots));
        assertEquals(7, new Carried(target, new Sources(Sources.defaults().enabled(), 1)).count(slots));
        var bag = SearchTarget.resolve(net.minecraft.resources.ResourceLocation.parse("minecraft:bundle"), false);
        assertEquals(1, new Carried(bag, Sources.defaults().without(Sources.Kind.NESTED)).count(slots));
    }
}
