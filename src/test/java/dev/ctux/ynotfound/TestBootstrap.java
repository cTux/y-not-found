package dev.ctux.ynotfound;

final class TestBootstrap {
    static void start() {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.neoforged.fml.loading.LoadingModList.of(java.util.List.of(), java.util.List.of(),
            java.util.List.of(), java.util.List.of(), java.util.Map.of());
        net.minecraft.server.Bootstrap.bootStrap();
    }
}
