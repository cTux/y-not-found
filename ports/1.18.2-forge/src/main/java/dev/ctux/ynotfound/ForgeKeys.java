package dev.ctux.ynotfound;

import net.minecraft.client.*;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = "ynotfound", value = Dist.CLIENT)
public final class ForgeKeys {
    private static final KeyMapping SEARCH = new KeyMapping("key.ynotfound.search", GLFW.GLFW_KEY_Y, "key.categories.inventory");

    @Mod.EventBusSubscriber(modid = "ynotfound", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Register {
        @SubscribeEvent public static void keys(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
            event.enqueueWork(() -> net.minecraftforge.client.ClientRegistry.registerKeyBinding(SEARCH));
        }
    }

    @SubscribeEvent public static void press(ScreenEvent.KeyboardKeyPressedEvent.Pre event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)
                || screen.getFocused() instanceof EditBox || !SEARCH.matches(event.getKeyCode(), event.getScanCode())) return;
        var slot = screen.getSlotUnderMouse();
        var connection = Minecraft.getInstance().getConnection();
        if (slot == null || !slot.hasItem() || connection == null) return;
        Minecraft.getInstance().player.chat("/ynotfound " + net.minecraft.core.Registry.ITEM.getKey(slot.getItem().getItem()));
        event.setCanceled(true);
    }
}
