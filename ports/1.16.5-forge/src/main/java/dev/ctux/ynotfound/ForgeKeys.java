package dev.ctux.ynotfound;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.inventory.ContainerScreen;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.inventory.container.Slot;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = "ynotfound", value = Dist.CLIENT)
public final class ForgeKeys {
    private static final KeyBinding SEARCH = new KeyBinding("key.ynotfound.search", GLFW.GLFW_KEY_Y, "key.categories.inventory");

    @Mod.EventBusSubscriber(modid = "ynotfound", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Register {
        @SubscribeEvent public static void keys(FMLClientSetupEvent event) {
            event.enqueueWork(() -> ClientRegistry.registerKeyBinding(SEARCH));
        }
    }

    @SubscribeEvent public static void press(GuiScreenEvent.KeyboardKeyPressedEvent.Pre event) {
        if (!(event.getGui() instanceof ContainerScreen) || !SEARCH.matchesKey(event.getKeyCode(), event.getScanCode())) return;
        Slot slot = ((ContainerScreen<?>) event.getGui()).getSlotUnderMouse();
        if (slot == null || !slot.getHasStack()) return;
        Minecraft.getInstance().player.sendChatMessage("/ynotfound " + slot.getStack().getItem().getRegistryName());
        event.setCanceled(true);
    }
}
