package dev.ctux.ynotfound;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.lwjgl.glfw.GLFW.*;

class HoverSearchTest {
    @Test void pressUsesActiveBindingAfterRebind() {
        // Simulate NeoForge's live keyboard state without a Minecraft window.
        var mapping = new KeyMapping("test.search", KeyConflictContext.GUI,
                InputConstants.Type.KEYSYM, GLFW_KEY_Y, "key.categories.inventory") {
            KeyModifier down = KeyModifier.NONE;

            @Override public boolean isActiveAndMatches(InputConstants.Key key) {
                return getKey().equals(key) && getKeyModifier() == down;
            }
        };
        assertTrue(HoverSearch.matchesPress(mapping, GLFW_KEY_Y, 21));
        mapping.setKeyModifierAndCode(KeyModifier.SHIFT, mapping.getKey());
        assertFalse(HoverSearch.matchesPress(mapping, GLFW_KEY_Y, 21));
        mapping.down = KeyModifier.SHIFT;
        assertTrue(HoverSearch.matchesPress(mapping, GLFW_KEY_Y, 21));
        assertFalse(HoverSearch.matchesPress(mapping, GLFW_KEY_U, 22));
    }
}
