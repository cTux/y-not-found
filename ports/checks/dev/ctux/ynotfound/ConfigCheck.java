package dev.ctux.ynotfound;

import java.nio.file.*;
import java.util.*;

public final class ConfigCheck {
    public static void main(String[] args) throws Exception {
        if (!Target.ID.equals(args[0])) throw new AssertionError("wrong config target");
        Path dir = Files.createTempDirectory(Paths.get(args[1]), "config");
        Path file = dir.resolve("ynotfound-" + Target.ID + "-server.properties");
        try {
            PortConfig config = new PortConfig(dir, Target.ID, Target.readers());
            InventorySearch search = new InventorySearch(config);
            UUID player = UUID.randomUUID();
            if (!search.accept(player, 0) || search.accept(player, 1999)
                    || !search.accept(UUID.randomUUID(), 1999) || !search.accept(player, 2000))
                throw new AssertionError("per-player cooldown");
            boolean offhand = !Target.ID.equals("1.7.10-forge");
            String locations = search.locations(i -> {
                if (i >= (offhand ? 41 : 40)) throw new AssertionError("nonexistent slot");
                return 1;
            }, i -> { throw new AssertionError("disabled ender chest"); });
            String expected = "hotbar ×9, inventory ×27, armor ×4" + (offhand ? ", offhand ×1" : "");
            if (!locations.equals(expected)) throw new AssertionError(locations);
            List<String> defaults = Files.readAllLines(file);
            if (!defaults.equals(Files.readAllLines(Paths.get(args[2])))) throw new AssertionError(defaults);
            for (PortConfig.Source source : Target.readers()) {
                if (config.has(source) != (source != PortConfig.Source.ENDER)) throw new AssertionError(source);
            }
            List<String> edits = Arrays.asList("players.inventory=false", "players.enderChest=true",
                "machines.modernIndustrialization=true");
            Files.write(file, edits);
            config = new PortConfig(dir, Target.ID, Target.readers());
            String edited = new InventorySearch(config).locations(i -> {
                if (i < 36) throw new AssertionError("disabled inventory");
                return 0;
            }, i -> 2);
            if (!edited.equals("ender chest ×54")) throw new AssertionError(edited);
            if (config.has(PortConfig.Source.INVENTORY) || !config.has(PortConfig.Source.ENDER)
                    || !Files.readAllLines(file).equals(edits)) throw new AssertionError("overrides");
        } finally {
            Files.deleteIfExists(file);
            Files.delete(dir);
        }
    }
}
