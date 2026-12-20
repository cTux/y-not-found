package dev.ctux.ynotfound.api.client;

import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.Event;

/** Client-only NeoForge game bus event. Return null when no supported ingredient is hovered. */
public final class RegisterHoverProvidersEvent extends Event {
    public record Target(Item item, Fluid fluid) {
        public Target {
            if ((item == null) == (fluid == null)) throw new IllegalArgumentException("Expected one ingredient");
        }
        public static Target of(Item item) { return new Target(item, null); }
        public static Target of(Fluid fluid) { return new Target(null, fluid); }
    }

    @FunctionalInterface
    public interface Registrar {
        void register(ResourceLocation id, Predicate<Screen> typing, Function<Screen, Target> hovered);
    }

    private final Registrar registrar;

    public RegisterHoverProvidersEvent(Registrar registrar) { this.registrar = registrar; }

    public void register(ResourceLocation id, Predicate<Screen> typing, Function<Screen, Target> hovered) {
        registrar.register(id, typing, hovered);
    }
}
