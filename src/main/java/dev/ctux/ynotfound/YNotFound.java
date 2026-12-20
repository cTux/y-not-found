package dev.ctux.ynotfound;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod("ynotfound")
public final class YNotFound {
    private PartySearch search;

    public YNotFound(IEventBus bus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, Sources.SPEC);
        // Required on both peers. NeoForge dispatches the handler on the server thread.
        bus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1")
            .playToServer(SearchRequest.TYPE, SearchRequest.CODEC, (request, context) -> {
                if (search == null || !(context.player() instanceof ServerPlayer player)) return;
                var target = SearchTarget.resolve(request.id(), request.fluid());
                if (target != null) search.start(player, target);
            }));
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> search = new PartySearch(event.getServer(), Integrations.start()));
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> search = null);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            if (search != null) search.tick();
        });
        NeoForge.EVENT_BUS.addListener((PlayerLoggedOutEvent event) -> {
            if (search != null && event.getEntity() instanceof ServerPlayer player) search.logout(player);
        });
    }
}
