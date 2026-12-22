package dev.ctux.ynotfound;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

final class ChatItems {
    static final ResourceLocation FONT = ResourceLocation.fromNamespaceAndPath("ynotfound", "icon");
    static final char MARKER = '\uE000';

    static net.minecraft.network.chat.MutableComponent name(String key) {
        // Sophisticated Storage expects two optional prefixes even for the base block name.
        return key.startsWith("block.sophisticatedstorage.")
            ? Component.translatable(key, "", "") : Component.translatable(key);
    }

    static Component link(net.minecraft.network.chat.MutableComponent name, ItemStack stack) {
        var hover = new HoverEvent(HoverEvent.Action.SHOW_ITEM, new HoverEvent.ItemStackInfo(stack));
        var style = name.getStyle().withHoverEvent(hover).withColor(0x79DEFF);
        return Component.empty().append(Component.literal(String.valueOf(MARKER)).setStyle(style.withFont(FONT)))
            .append(name.setStyle(style));
    }
}
