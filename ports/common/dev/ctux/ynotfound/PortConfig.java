package dev.ctux.ynotfound;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class PortConfig {
    public enum Source {
        INVENTORY("players.inventory"), ARMOR("players.armor"), OFFHAND("players.offhand"),
        ENDER("players.enderChest"), CHEST("vanilla.chests"), BARREL("vanilla.barrels"),
        SHULKER("vanilla.shulkerBoxes"), PARTY("players.partyInventories"), CLAIMS("claims.ftbChunks");
        final String key;
        Source(String key) { this.key = key; }
    }

    private final Set<Source> enabled = EnumSet.noneOf(Source.class);

    public PortConfig(Path directory, String target, Set<Source> readers) {
        Path file = directory.resolve("ynotfound-" + target + "-server.properties");
        Properties values = new Properties();
        try {
            Files.createDirectories(directory);
            if (!Files.exists(file)) {
                try (BufferedWriter out = Files.newBufferedWriter(file, StandardOpenOption.CREATE_NEW)) {
                    for (Source source : readers) {
                        out.write(source.key + "=" + (source != Source.ENDER));
                        out.newLine();
                    }
                }
            }
            try (Reader input = Files.newBufferedReader(file)) { values.load(input); }
        } catch (IOException error) {
            throw new UncheckedIOException("Cannot read " + file, error);
        }
        for (Source source : readers) {
            if (Boolean.parseBoolean(values.getProperty(source.key, String.valueOf(source != Source.ENDER))))
                enabled.add(source);
        }
    }

    boolean has(Source source) { return enabled.contains(source); }
}
