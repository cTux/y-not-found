package dev.ctux.ynotfound;

import net.minecraft.client.*;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

@Mod(value = "ynotfound", dist = Dist.CLIENT)
public final class NeoKeys {
    public NeoKeys(IEventBus bus) {
        var search = new KeyMapping("key.ynotfound.search", GLFW.GLFW_KEY_Y, KeyMapping.Category.INVENTORY);
        bus.addListener((RegisterKeyMappingsEvent event) -> event.register(search));
        NeoForge.EVENT_BUS.addListener((ScreenEvent.KeyPressed.Pre event) -> {
            if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)
                    || screen.getFocused() instanceof EditBox || !search.matches(event.getKeyEvent())) return;
            var slot = screen.getSlotUnderMouse();
            var connection = Minecraft.getInstance().getConnection();
            if (slot == null || !slot.hasItem() || connection == null) return;
            connection.sendCommand("ynotfound " + BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()));
            event.setCanceled(true);
        });
    }
}
