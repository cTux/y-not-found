package dev.ctux.ynotfound;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ViewerClasspathTest {
    @Test void canLoadClientAndResolveOrdinaryItems() throws Exception {
        TestBootstrap.start();
        var viewer = System.getProperty("viewer", "all");
        var apis = java.util.Map.of("emi", "dev.emi.emi.api.EmiApi",
            "jei", "mezz.jei.api.IModPlugin", "rei", "me.shedaniel.rei.api.client.REIRuntime");
        for (var api : apis.entrySet()) {
            if (!viewer.equals("all") && !viewer.equals(api.getKey())) {
                assertThrows(ClassNotFoundException.class, () -> Class.forName(api.getValue()));
            }
        }
        HoverSearch.class.getDeclaredMethods();
        var retained = new java.util.concurrent.atomic.AtomicReference<
            dev.ctux.ynotfound.api.client.RegisterHoverProvidersEvent>();
        HoverSearch.viewers(id -> false, retained::set);
        assertThrows(IllegalStateException.class, () -> retained.get().register(
            net.minecraft.resources.ResourceLocation.parse("example:late"), screen -> false, screen -> null));
        var providers = HoverSearch.viewers(id -> viewer.equals("all") ||
            viewer.equals(id.equals("roughlyenoughitems") ? "rei" : id), event ->
                event.register(net.minecraft.resources.ResourceLocation.parse("example:screen"), screen -> true,
                    screen -> dev.ctux.ynotfound.api.client.RegisterHoverProvidersEvent.Target.of(
                        net.minecraft.world.level.material.Fluids.WATER)));
        assertEquals(switch (viewer) { case "none" -> 1; case "all" -> 4; default -> 2; }, providers.size());
        assertTrue(providers.getLast().typing().test(null));
        assertSame(net.minecraft.world.level.material.Fluids.WATER, providers.getLast().hovered().apply(null).fluid());
        assertEquals("minecraft:diamond", HoverSearch.request(net.minecraft.world.item.Items.DIAMOND).id().toString());
        switch (viewer) {
            case "emi" -> Class.forName("dev.ctux.ynotfound.HoverSearch$Emi").getDeclaredMethods();
            case "jei" -> Class.forName("dev.ctux.ynotfound.JeiHover").getDeclaredMethods();
            case "rei" -> Class.forName("dev.ctux.ynotfound.ReiHover").getDeclaredMethods();
        }
    }
}
