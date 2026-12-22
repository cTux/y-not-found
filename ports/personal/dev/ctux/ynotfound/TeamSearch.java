package dev.ctux.ynotfound;

import net.minecraft.server.level.ServerPlayer;

final class TeamSearch {
    static boolean search(ServerPlayer player, ItemSearch.Scan scan) {
        String provider = System.getenv("Y_NOT_FOUND_CLAIMS");
        return provider != null && !provider.equals("standalone");
    }
}
