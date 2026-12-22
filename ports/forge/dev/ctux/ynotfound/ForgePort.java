package dev.ctux.ynotfound;

import java.util.EnumSet;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;

@Mod("ynotfound")
public final class ForgePort {
    public ForgePort() {
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
            new ItemSearch(new PortConfig(FMLPaths.CONFIGDIR.get(), Target.ID, Target.readers()))
                .register(event.getDispatcher()));
    }
}
