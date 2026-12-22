package dev.ctux.ynotfound;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;

final class ClientCommand {
    static void send(Item item) {
        Minecraft.getInstance().player.commandUnsigned("ynotfound " + net.minecraft.core.Registry.ITEM.getKey(item));
    }
}
