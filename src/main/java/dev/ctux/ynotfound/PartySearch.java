package dev.ctux.ynotfound;

import static dev.ctux.ynotfound.Sources.Kind.*;
import dev.ctux.ynotfound.api.ClaimAccess;
import dev.ctux.ynotfound.api.ClaimAccess.Area;
import java.util.*;
import net.minecraft.Util;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.chunk.LevelChunk;

// All access to the live world stays on the server thread.
final class PartySearch {
    private final MinecraftServer server;
    private final LastSeen history;
    private final SearchQueue searches = new SearchQueue();

    private final SearchCache cache = new SearchCache();
    private final Integrations integrations;
    private final String configured = System.getenv("Y_NOT_FOUND_CLAIMS");

    PartySearch(MinecraftServer server, Integrations integrations) {
        this.integrations = integrations;
        this.server = server;
        history = server.overworld().getDataStorage().computeIfAbsent(LastSeen.FACTORY, "ynotfound_stock");
    }

    void logout(ServerPlayer player) {
        cache.logout(player.getUUID());
        var sources = Sources.current();
        if (!shareInventories(sources) || !sources.has(OFFLINE) || !sources.has(HISTORY)) return;
        var grant = integrations.resolve(player, configured);
        if (!grant.id().equals(player.getUUID())) history.logout(grant.historyId(), player, sources);
    }

    int start(ServerPlayer player, SearchTarget target) {
        long now = Util.getMillis();
        UUID id = player.getUUID();
        if (!searches.tryRequest(id, now))
            return reply(player, "Please wait 2 seconds between searches.");
        var sources = Sources.current();
        if (target.fluid() != null && !sources.has(FLUIDS)) return reply(player, "Fluid search is disabled.");
        Job job;
        try {
            job = new Job(player, integrations.resolve(player, configured), target, sources);
            var key = cache.isEmpty() ? null : job.cacheKey();
            var cached = key == null ? null : cache.get(key, job.access, Util.getMillis());
            if (cached != null) {
                searches.accepted(id, now);
                replyTarget(player, "", target, cached);
                return 1;
            }
        } catch (LinkageError | RuntimeException failure) {
            System.getLogger("ynotfound").log(System.Logger.Level.WARNING, "Cannot enumerate claims", failure);
            reply(player, "Claims unavailable. Searching your inventory only.");
            job = new Job(player, Access.personal(player), target, sources);
        }
        searches.add(id, now, job::stepSafely);
        replyTarget(player, "Searching for ", target, Component.literal("…"));
        return 1;
    }

    private static void replyTarget(ServerPlayer player, String prefix, SearchTarget target, Component suffix) {
        var name = target.item() == null ? Component.literal(target.key())
            : ChatItems.link(Component.translatable(target.item().getDescriptionId()), new ItemStack(target.item()));
        player.sendSystemMessage(Component.literal("[Y Not Found] " + prefix).append(name).append(suffix));
    }

    private static int reply(ServerPlayer player, String text) {
        player.sendSystemMessage(Component.literal("[Y Not Found] " + text));
        return 0;
    }

    void tick() {
        cache.expire(Util.getMillis());
        searches.tick(System::nanoTime);
    }

    private final class Job {
        final ServerPlayer player;
        final UUID teamId;
        final UUID grantId;
        final ClaimAccess access;
        final Sources sources;
        final String historyPrefix;
        final boolean sharing, cacheable;
        final SearchTarget target;
        final List<Area> claims;
        final Stock.Result result;
        final List<Area> checked = new ArrayList<>();
        final List<Area> historical = new ArrayList<>();
        final long deadline = Util.getMillis() + 15_000;
        int cursor, skipped, offline, online;
        final Carried bags;
        ClaimScan scan;

        String key(Area owned) {
            return historyPrefix + owned.dimension() + "/" + owned.pos().toLong() + "/"
                + owned.time() + "/" + target.key();
        }

        Job(ServerPlayer player, Access.Grant team, SearchTarget target, Sources sources) {
            this.player = player;
            this.access = team.access();
            this.sources = sources;
            this.sharing = shareInventories(sources);
            // Custom and regional providers may have additional position or stash checks.
            this.cacheable = !team.provider().startsWith("api/") && !(access instanceof ClaimAccess.Regional);
            this.teamId = team.historyId();
            this.grantId = team.id();
            this.historyPrefix = sources.historyKey() + "/" + integrations.historyScope(player.getUUID(), sources)
                + (sources.has(CHANNELS) || sources.has(QIO) ? player.getUUID() + "/" : "") + teamId + "/";
            this.target = target;
            this.bags = new Carried(target, sources, player.getUUID(), integrations);
            this.result = new Stock.Result(target.fluid() != null);
            this.claims = List.copyOf(access.areas());
        }

        SearchCache.Key cacheKey() {
            if (!cacheable || !grantId.equals(access.id())) return null;
            var members = Set.copyOf(access.members());
            var onlineIds = new HashSet<UUID>();
            for (var member : members)
                if (server.getPlayerList().getPlayer(member) != null) onlineIds.add(member);
            boolean stash = sources.has(STASH) && access instanceof SearchCache.StashPermission permission
                && permission.canUseStash();
            return new SearchCache.Key(player.getUUID(), target.key(), sources, teamId, sharing, stash,
                members, Set.copyOf(onlineIds), claims);
        }

        boolean allowed(Area owned) {
            return access.allowed(owned);
        }

        boolean stepSafely() {
            try {
                return step();
            } catch (RuntimeException | LinkageError failure) {
                System.getLogger("ynotfound").log(System.Logger.Level.WARNING, "Party search failed", failure);
                reply(player, "Search unavailable. No results returned.");
                return true;
            }
        }

        boolean step() {
            if (server.getPlayerList().getPlayer(player.getUUID()) != player) return true;
            if (!access.valid() || !grantId.equals(access.id()) || (scan == null && !sources.matchesCurrent())) {
                reply(player, "Access or settings changed. Search cancelled.");
                return true;
            }
            if (Util.getMillis() < deadline && (scan != null || cursor < claims.size())) {
                if (scan != null) {
                    if (scan.advance()) {
                        if (sources.has(HISTORY) && checked.getLast().time() > 0 && scan.skipped == 0 && bags.skipped == 0 && allowed(checked.getLast()))
                            history.store(key(checked.getLast()), scan.total);
                        skipped += scan.skipped;
                        scan = null;
                    }
                    return false;
                }
                var owned = claims.get(cursor++);
                if (!allowed(owned)) return false;
                var level = server.getLevel(ResourceKey.create(Registries.DIMENSION, owned.dimension()));
                LevelChunk chunk = level == null ? null :
                    level.getChunkSource().getChunkNow(owned.pos().x, owned.pos().z);
                if (chunk == null) {
                    if (sources.has(HISTORY) && owned.time() > 0) historical.add(owned);
                    return false;
                }
                checked.add(owned);
                scan = new ClaimScan(chunk, bags, result, access, owned);
                return false;
            }
            if ((scan != null && !sources.matchesCurrent()) || !checked.stream().allMatch(this::allowed)) {
                reply(player, "Claim access changed. Please search again.");
                return true;
            }
            String id = target.key();
            for (UUID member : access.members()) {
                ServerPlayer other = server.getPlayerList().getPlayer(member);
                if (other == null) {
                    offline++;
                    if (target.item() != null && sources.has(HISTORY) && sources.has(OFFLINE) && sharing && result.needsHistory())
                        history.offline(teamId, member, id, result, sources);
                    continue;
                }
                if (other != player && !sharing) continue;
                online++;
                String name = other.getGameProfile().getName();
                String dimension = other.level().dimension().location().toString();
                var pos = other.blockPosition();
                result.recordPlayer(name, "inventory", dimension, pos, bags.personal(other));
                integrations.equipment(other, bags, (label, amount) ->
                    result.recordPlayer(name, label, dimension, pos, amount));
            }
            for (var owned : historical) {
                if (!result.needsHistory()) break;
                if (allowed(owned)) history.unloaded(key(owned), owned.dimension() + " chunk " + owned.pos(), result);
            }
            result.record("Party stash", integrations.stash(access, bags), 0);
            if (sources.has(ENDER)) result.record("Your Ender chest", bags.count(player.getEnderChestInventory()), 0);
            skipped += bags.skipped;
            var response = Component.literal(" — ").append(result.message())
                .append("\nChecked " + (checked.size() - (scan == null ? 0 : 1)) + "/" + claims.size()
                + " claims, " + online + " inventories (" + offline + " offline)."
                + (sharing ? "" : " Party inventory sharing disabled.")
                + (skipped == 0 ? "" : " Skipped " + skipped + " sources.")
                + "\nLive totals cover supported loaded storage only.");
            if (scan == null && cursor == claims.size() && skipped == 0) {
                var key = cacheKey();
                if (key != null) cache.put(key, response, Util.getMillis());
            }
            replyTarget(player, "", target, response);
            return true;
        }
    }

    private static boolean shareInventories(Sources sources) {
        String setting = System.getenv("Y_NOT_FOUND_SHARE_INVENTORIES");
        if (setting == null) setting = System.getenv("ASK_CHAT_GPT_SHARE_INVENTORIES");
        return sources.has(PARTY) && !"false".equalsIgnoreCase(setting);
    }
}
