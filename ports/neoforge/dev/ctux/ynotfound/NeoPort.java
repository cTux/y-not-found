package dev.ctux.ynotfound;

import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@Mod("ynotfound")
public final class NeoPort {
    public NeoPort() {
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
            new ItemSearch(new PortConfig(FMLPaths.CONFIGDIR.get(), Target.ID, Target.readers()))
                .register(event.getDispatcher()));
    }
}
