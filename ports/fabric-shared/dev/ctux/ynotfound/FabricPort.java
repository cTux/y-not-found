package dev.ctux.ynotfound;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;

public final class FabricPort implements ModInitializer {
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) ->
            new ItemSearch(new PortConfig(FabricLoader.getInstance().getConfigDir(), Target.ID, Target.readers()))
                .register(dispatcher));
    }
}
