package dev.ctux.ynotfound;

import dev.ctux.ynotfound.api.client.RegisterHoverProvidersEvent;
import dev.ctux.ynotfound.api.client.RegisterHoverProvidersEvent.Target;
import java.util.*;
import java.util.function.*;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.platform.InputConstants;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.ListEmiIngredient;
import dev.emi.emi.screen.RecipeScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

@Mod(value = "ynotfound", dist = Dist.CLIENT)
public final class HoverSearch {
    private final KeyMapping search = new KeyMapping("key.ynotfound.search", KeyConflictContext.GUI,
        InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, "key.categories.inventory");
    record Viewer(Predicate<Screen> typing, Function<Screen, Target> hovered) {}

    private List<Viewer> viewers = List.of();

    static List<Viewer> viewers(Predicate<String> loaded, Consumer<RegisterHoverProvidersEvent> post) {
        class Providers implements RegisterHoverProvidersEvent.Registrar {
            final Map<ResourceLocation, Viewer> entries = new LinkedHashMap<>();
            boolean closed;

            public void register(ResourceLocation id, Predicate<Screen> typing, Function<Screen, Target> hovered) {
                if (closed) throw new IllegalStateException("Hover registration has closed");
                var viewer = new Viewer(Objects.requireNonNull(typing), Objects.requireNonNull(hovered));
                if (entries.putIfAbsent(Objects.requireNonNull(id), viewer) != null)
                    throw new IllegalArgumentException("Duplicate hover provider " + id);
            }
        }
        var providers = new Providers();
        var event = new RegisterHoverProvidersEvent(providers);
        if (loaded.test("emi")) event.register(ResourceLocation.parse("emi:hover"),
            screen -> Emi.typing(), screen -> target(Emi.hovered(screen)));
        if (loaded.test("jei")) event.register(ResourceLocation.parse("jei:hover"),
            screen -> JeiHover.typing(), screen -> target(JeiHover.hovered()));
        if (loaded.test("roughlyenoughitems")) event.register(ResourceLocation.parse("roughlyenoughitems:hover"),
            screen -> ReiHover.typing(screen), screen -> target(ReiHover.hovered(screen)));
        post.accept(event);
        providers.closed = true;
        return List.copyOf(providers.entries.values());
    }

    private static Target target(Object value) {
        if (value instanceof Item item) return Target.of(item);
        if (value instanceof Fluid fluid) return Target.of(fluid);
        return null;
    }

    private boolean held;
    private Item tooltipItem;

    public HoverSearch(IEventBus bus) {
        bus.addListener((RegisterKeyMappingsEvent event) -> {
            event.register(search);
            viewers = viewers(ModList.get()::isLoaded, NeoForge.EVENT_BUS::post);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, this::press);
        NeoForge.EVENT_BUS.addListener((ScreenEvent.KeyReleased.Pre event) -> {
            // The modifier may already be up when the base key is released.
            if (search.matches(event.getKeyCode(), event.getScanCode())) held = false;
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Opening event) -> {
            held = false;
            tooltipItem = null;
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Render.Pre event) -> tooltipItem = null);
        NeoForge.EVENT_BUS.addListener((RenderTooltipEvent.Pre event) -> {
            if (!event.getItemStack().isEmpty()) tooltipItem = event.getItemStack().getItem();
        });
    }

    static boolean matchesPress(KeyMapping mapping, int keyCode, int scanCode) {
        return mapping.isActiveAndMatches(InputConstants.getKey(keyCode, scanCode));
    }

    private void press(ScreenEvent.KeyPressed.Pre event) {
        if (!matchesPress(search, event.getKeyCode(), event.getScanCode())) return;
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null) return;
        Screen screen = event.getScreen();
        if (screen.getFocused() instanceof EditBox) return;
        for (var viewer : viewers) {
            try {
                if (viewer.typing().test(screen)) return;
            } catch (RuntimeException | LinkageError unavailable) {
                return; // Never consume a key when text focus is uncertain.
            }
        }
        Object key = null;
        for (var viewer : viewers) {
            try {
                var target = viewer.hovered().apply(screen);
                if (target == null) continue;
                key = target.item() == null ? target.fluid() : target.item();
                break;
            } catch (RuntimeException | LinkageError unavailable) {
                // Other viewers and ordinary slots are still usable.
            }
        }
        if (key == null && screen instanceof AbstractContainerScreen<?> container) {
            var slot = container.getSlotUnderMouse();
            if (slot != null && slot.hasItem()) key = slot.getItem().getItem();
        }
        var request = request(key == null ? tooltipItem : key);
        if (request == null) return;
        event.setCanceled(true);
        if (!held) connection.send(request);
        held = true;
    }

    static SearchRequest request(Object key) {
        if (key instanceof Item item && item != Items.AIR)
            return new SearchRequest(BuiltInRegistries.ITEM.getKey(item), false);
        else if (key instanceof Fluid fluid && fluid != Fluids.EMPTY)
            return new SearchRequest(BuiltInRegistries.FLUID.getKey(fluid), true);
        return null;
    }

    static final class Emi {
        static boolean typing() {
            return EmiApi.isSearchFocused();
        }

        static Object hovered(Screen screen) {
            var ingredient = screen instanceof RecipeScreen recipes ? recipes.getHoveredStack() : null;
            if (ingredient == null || ingredient.isEmpty()) ingredient = EmiApi.getHoveredStack(true).getStack();
            return key(ingredient, System.currentTimeMillis());
        }

        static Object key(EmiIngredient ingredient, long millis) {
            // EMI 1.1 cycles list ingredients once a second and renders the first stack of tags.
            while (ingredient instanceof ListEmiIngredient list) {
                var choices = list.getIngredients();
                if (choices.isEmpty()) return null;
                ingredient = choices.get((int) ((millis / 1000) % choices.size()));
            }
            if (ingredient == null || ingredient.isEmpty()) return null;
            return ingredient.getEmiStacks().getFirst().getKey();
        }
    }
}
