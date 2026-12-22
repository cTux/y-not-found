package dev.ctux.ynotfound;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;

final class ClientCommand {
    static void send(Item item) {
        Minecraft.getInstance().getConnection().sendCommand("ynotfound " + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item));
    }
}
