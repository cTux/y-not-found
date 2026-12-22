package dev.ctux.ynotfound;

import static dev.ctux.ynotfound.PortConfig.Source.*;
import net.minecraft.server.level.ServerPlayer;

final class TeamSearch {
    static boolean search(ServerPlayer player, ItemSearch.Scan scan) {
        String provider = System.getenv("Y_NOT_FOUND_CLAIMS");
        if ("standalone".equals(provider)) return false;
        if (provider != null && !provider.equals("ftbchunks") && !provider.equals("ftbteams")) return true;
        if (!Target.loaded("ftbteams")) return provider != null || Target.loaded("ftbchunks");
        if ("ftbchunks".equals(provider) && !Target.loaded("ftbchunks")) return true;
        try {
            boolean chunks = Target.loaded("ftbchunks") && !"ftbteams".equals(provider);
            var access = FtbAccess.find(player, chunks);
            if (access == null || !access.valid()) return true;
            String sharing = System.getenv("Y_NOT_FOUND_SHARE_INVENTORIES");
            if (sharing == null) sharing = System.getenv("ASK_CHAT_GPT_SHARE_INVENTORIES");
            if (scan.enabled(PARTY) && !"false".equalsIgnoreCase(sharing)) {
                for (var id : java.util.Set.copyOf(access.members())) {
                    if (!access.valid() || !access.members().contains(id)) return true;
                    if (id.equals(player.getUUID())) continue;
                    var member = player.getServer().getPlayerList().getPlayer(id);
                    if (member != null) scan.member(member);
                }
            }
            if (chunks && scan.enabled(CLAIMS)) {
                int limit = 512;
                for (var area : access.areas()) {
                    if (--limit < 0) { scan.partial(); break; }
                    if (!access.valid()) return true;
                    var level = area.level(player);
                    if (level == null || !access.allowed(area)) continue;
                    if (!scan.chunk(level, area.pos().x, area.pos().z,
                            () -> access.valid() && access.allowed(area))) break;
                }
            }
        } catch (LinkageError | RuntimeException failure) {
            System.getLogger("ynotfound").log(System.Logger.Level.WARNING, "FTB search unavailable", failure);
            Storage.reply(player, Storage.literal("[Y Not Found] Team results may be incomplete."));
        }
        return true;
    }
}
