package dev.ctux.ynotfound;

import java.util.*;
import static dev.ctux.ynotfound.Sources.Kind.*;
import net.neoforged.neoforge.common.ModConfigSpec;

// Take one immutable snapshot per search. Names are also used for history isolation.
record Sources(Set<Kind> enabled, int depth) {
    enum Kind {
        INVENTORY("players.inventory"), ARMOR("players.armor"), OFFHAND("players.offhand"),
        CURIOS("players.curios"), ENDER("players.enderChest", false), PARTY("players.partyInventories"),
        STASH("players.partyStash"), OFFLINE("players.offlineInventories"),
        CHESTS("vanilla.chests"), BARRELS("vanilla.barrels"), SHULKERS("vanilla.shulkerBoxes"),
        BUNDLES("vanilla.bundles"), MACHINES("vanilla.machines"), VEHICLES("vanilla.vehicles"),
        ANIMALS("vanilla.animals"), OTHER("vanilla.otherContainers"),
        BACKPACKS("portable.sophisticatedBackpacks"), TRAVELER("portable.travelersBackpack"),
        BANK("portable.bankStorage"), TANK("portable.tankStorage"), BELT("portable.toolBelts"),
        QUIVERS("portable.quivers"), PORTABLE("portable.containerComponents"),
        SOPHISTICATED("storage.sophisticatedStorage"), FUNCTIONAL("storage.functionalStorage"),
        DRAWERS("storage.storageDrawers"), IRON("storage.ironChests"), SUPPLEMENTARIES("storage.supplementaries"),
        ENGINEERING("storage.immersiveEngineering"), FARMERS("storage.farmersDelight"),
        KITCHEN("storage.cookingForBlockheads"), AE("networks.appliedEnergistics2"),
        MEGA("networks.megaCells"), RS("networks.refinedStorage"),
        TOMS("networks.tomsSimpleStorage"),
        CHANNELS("networks.enderStorage", false), QIO("networks.mekanismQIO", false),
        MI("machines.modernIndustrialization"), MEKANISM("machines.mekanism"), CREATE("machines.create"),
        ORITECH("machines.oritech"), INDUSTRIAL("machines.industrialForegoing"),
        ARS("storage.arsNouveau"), OCCULT("storage.occultism"), RF("storage.rfToolsStorage"),
        ACTUALLY("machines.actuallyAdditions"), BEES("machines.productiveBees"),
        INTEGRATED("machines.integratedDynamics"), BOTANIA("storage.botania"),
        DANK("portable.dankStorage", false),
        NESTED("advanced.nestedContainers"), FLUIDS("advanced.fluidStorage"),
        GENERIC("advanced.genericContainers", false), ITEMS("advanced.genericItemHandlers", false),
        TANKS("advanced.genericFluidHandlers", false), HISTORY("advanced.historicalResults"),
        PLACED("advanced.placedBlocks"), EXTENSIONS("advanced.extensionInventories");

        final String path;
        final boolean initial;
        Kind(String path) { this(path, true); }
        Kind(String path, boolean initial) { this.path = path; this.initial = initial; }
    }

    private static final Kind[] KINDS = Kind.values();
    private static final Map<Kind, ModConfigSpec.BooleanValue> OPTIONS = new EnumMap<>(Kind.class);
    private static final ModConfigSpec.IntValue DEPTH;
    static final ModConfigSpec SPEC;
    static {
        var builder = new ModConfigSpec.Builder();
        for (var kind : KINDS) OPTIONS.put(kind, builder.define(kind.path, kind.initial));
        DEPTH = builder.defineInRange("advanced.maxNestingDepth", 4, 0, 8);
        SPEC = builder.build();
    }

    Sources { enabled = Set.copyOf(enabled); }
    static Sources defaults() {
        var set = EnumSet.allOf(Kind.class);
        set.removeIf(k -> !k.initial);
        return new Sources(set, 4);
    }
    static Sources current() {
        var set = EnumSet.allOf(Kind.class);
        set.removeIf(k -> !OPTIONS.get(k).get());
        return new Sources(set, DEPTH.get());
    }
    boolean matchesCurrent() {
        if (depth != DEPTH.get()) return false;
        for (Kind kind : KINDS)
            if (has(kind) != OPTIONS.get(kind).get()) return false;
        return true;
    }
    boolean has(Kind kind) { return enabled.contains(kind); }
    Sources without(Kind kind) {
        var set = EnumSet.noneOf(Kind.class);
        set.addAll(enabled);
        set.remove(kind);
        return new Sources(set, depth);
    }
    boolean block(String mod, String path, boolean fluid) {
        return block(mod, path, fluid, false);
    }
    boolean block(String mod, String path, boolean fluid, boolean custom) {
        if (custom && !has(EXTENSIONS)) return false;
        if (fluid && !has(FLUIDS)) return false;
        if (mod.equals("enderstorage")) return has(CHANNELS) && (path.equals("ender_chest") || path.equals("ender_tank"));
        if (mod.equals("mekanism") && path.equals("qio_drive_array")) return has(QIO) && !fluid;
        if (mod.equals("toms_storage")) return has(TOMS) && (path.equals("filing_cabinet")
            || path.equals("open_crate") || path.equals("crafting_terminal"));
        if (mod.equals("occultism")) return has(OCCULT)
            && (path.equals("storage_controller") || path.equals("storage_controller_dark"));
        if (path.contains("creative") || path.contains("controller") || path.contains("proxy")
            || path.contains("interface") || path.contains("link") || path.contains("ender_")
            || path.contains("terminal") || path.contains("connector") || path.contains("remote")) return false;
        return switch (mod) {
            case "minecraft" -> switch (path) {
                case "chest", "trapped_chest" -> has(CHESTS);
                case "barrel" -> has(BARRELS);
                case "furnace", "blast_furnace", "smoker", "hopper", "dispenser", "dropper",
                    "brewing_stand", "crafter" -> has(MACHINES);
                default -> has(path.endsWith("shulker_box") ? SHULKERS : OTHER);
            };
            case "ae2" -> has(AE) || has(MEGA);
            case "refinedstorage" -> has(RS) && (path.equals("disk_drive") || path.endsWith("_storage_block"));
            case "cookingforblockheads" -> has(KITCHEN);
            case "sophisticatedbackpacks" -> has(BACKPACKS);
            case "sophisticatedstorage" -> has(SOPHISTICATED);
            case "modern_industrialization", "extended_industrialization", "extendedindustrialization" -> has(MI);
            case "functionalstorage" -> has(FUNCTIONAL) && !path.contains("ender");
            case "storagedrawers" -> has(DRAWERS) && path.contains("drawer");
            case "ironchest", "ironchests" -> has(IRON) && path.endsWith("chest");
            case "bankstorage" -> has(BANK) && path.contains("dock");
            case "tankstorage" -> has(TANK) && path.contains("dock");
            case "travelersbackpack" -> has(TRAVELER);
            case "supplementaries" -> has(SUPPLEMENTARIES) && (path.equals("sack") || path.equals("jar"));
            case "farmersdelight" -> has(FARMERS) && (path.endsWith("cabinet") || path.equals("basket") || path.equals("cooking_pot"));
            case "immersiveengineering" -> has(ENGINEERING) && (path.endsWith("crate") || path.contains("toolbox")
                || path.equals("metal_barrel") || path.equals("wooden_barrel"));
            case "create" -> has(CREATE) && (path.endsWith("toolbox") || path.equals("depot")
                || path.equals("basin") || path.equals("item_vault") || path.equals("fluid_tank"));
            case "mekanism" -> has(MEKANISM) && !path.contains("qio") && !path.contains("entangloporter")
                && !path.contains("port") && !path.contains("security") && !path.contains("bounding");
            case "oritech" -> has(ORITECH) && !path.contains("extender") && !path.contains("addon");
            case "industrialforegoing" -> has(INDUSTRIAL) && !path.contains("black_hole_controller");
            case "ars_nouveau" -> has(ARS) && (path.equals("archwood_chest") || path.equals("repository"));
            case "rftoolsstorage" -> has(RF) && path.equals("modular_storage");
            case "productivebees" -> has(BEES) && (path.endsWith("centrifuge")
                || path.startsWith("advanced_") && path.endsWith("_beehive"));
            case "actuallyadditions" -> has(ACTUALLY) && (path.contains("crate") || path.startsWith("crusher")
                || path.equals("fermenting_barrel") || path.equals("canola_press") || path.equals("powered_furnace"));
            case "integrateddynamics" -> has(INTEGRATED) && (path.endsWith("squeezer") || path.endsWith("drying_basin"));
            case "botania" -> has(BOTANIA) && (path.equals("open_crate") || path.equals("crafty_crate")
                || path.equals("apothecary_default"));
            case "lootr", "yigd", "enderstorage", "toms_storage", "tomsstorage", "megacells",
                "advanced_ae", "extendedae", "integratedterminals", "storagenetwork", "dankstorage" -> false;
            default -> custom || has(GENERIC) || has(fluid ? TANKS : ITEMS);
        };
    }

    boolean slot(int index) {
        return index >= 0 && index <= 40 && has(index < 36 ? Kind.INVENTORY : index < 40 ? Kind.ARMOR : Kind.OFFHAND);
    }
    String historyKey() {
        var bits = new BitSet();
        // Extension readers have a separate scope. Preserve existing vanilla history keys.
        for (Kind kind : enabled) if (kind != EXTENSIONS) bits.set(kind.ordinal());
        return "v1/" + depth + "/" + HexFormat.of().formatHex(bits.toByteArray());
    }
}
