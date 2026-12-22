package dev.ctux.ynotfound;

import java.util.EnumSet;
import static dev.ctux.ynotfound.PortConfig.Source.*;

final class Target {

    static boolean loaded(String mod) { return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded(mod); }
    static final String ID = "1.20.1-fabric";
    static EnumSet<PortConfig.Source> readers() {
        return EnumSet.of(INVENTORY, ARMOR, OFFHAND, ENDER, CHEST, BARREL, SHULKER, PARTY, CLAIMS);
    }
}
