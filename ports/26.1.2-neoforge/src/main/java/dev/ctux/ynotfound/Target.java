package dev.ctux.ynotfound;

import java.util.EnumSet;
import static dev.ctux.ynotfound.PortConfig.Source.*;

final class Target {
    static final String ID = "26.1.2-neoforge";
    static EnumSet<PortConfig.Source> readers() {
        return EnumSet.of(INVENTORY, ARMOR, OFFHAND, ENDER, CHEST, BARREL, SHULKER);
    }
}
