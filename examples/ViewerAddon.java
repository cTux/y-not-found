package example;

import dev.ctux.ynotfound.api.client.RegisterHoverProvidersEvent;
import dev.ctux.ynotfound.api.client.RegisterHoverProvidersEvent.Target;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.NeoForge;

// Call only from the physical client's mod constructor.
public final class ViewerAddon {
    public interface IngredientScreen {
        boolean editingText();
        Target hoveredIngredient(); // Target.of(item), Target.of(fluid), or null
    }

    public static void install() {
        NeoForge.EVENT_BUS.addListener((RegisterHoverProvidersEvent event) ->
            event.register(ResourceLocation.parse("exampleviewer:recipe"),
                screen -> screen instanceof IngredientScreen ui && ui.editingText(),
                screen -> screen instanceof IngredientScreen ui ? ui.hoveredIngredient() : null));
    }
}
