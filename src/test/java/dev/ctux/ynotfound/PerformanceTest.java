package dev.ctux.ynotfound;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class PerformanceTest {
    @BeforeAll static void bootstrap() { TestBootstrap.start(); }

    private static LevelChunkSection section(Block block) {
        return new LevelChunkSection(new PalettedContainer<>(Block.BLOCK_STATE_REGISTRY,
            block.defaultBlockState(), PalettedContainer.Strategy.SECTION_STATES), null);
    }

    @Test void plainChatLinesAreInspectedOnceAcrossFrames() {
        int[] scans = {0};
        net.minecraft.util.FormattedCharSequence line = sink -> {
            scans[0]++;
            return sink.accept(0, net.minecraft.network.chat.Style.EMPTY, 'a');
        };
        for (int frame = 0; frame < 120; frame++) ChatIcons.draw(null, null, line, 0, 0);
        assertEquals(1, scans[0]);
    }

    @Test void cachedGettersReadCurrentValuesAndKeepOverloadsSeparate() {
        var values = new ArrayList<>(List.of("one"));
        assertEquals(1, OptionalApi.call(values, "size"));
        values.add("two");
        assertEquals(2, OptionalApi.call(values, "size"));
        assertEquals("two", OptionalApi.call(values, "get", int.class, 1));
        assertEquals(0, OptionalApi.call(new ArrayList<>(), "size"));
    }

    @Test void skipsAbsentPalettesInBoundedBatches() {
        var sections = new LevelChunkSection[25];
        Arrays.fill(sections, section(Blocks.AIR));
        sections[24] = section(Blocks.STONE);
        var result = new Stock.Result();
        var scan = new PlacedScan(Blocks.STONE, null);
        assertFalse(scan.advance(sections, new ChunkPos(-1, 2), -64, "world", result));
        assertEquals("No matches in checked sources.", result.describe());
        assertTrue(scan.advance(sections, new ChunkPos(-1, 2), -64, "world", result));
        assertTrue(result.describe().contains("world near -16, 320, 32 (4096 placed)"));
    }

    @Test void regionalScanResumesWithoutRepeatingPositionsOrReportingIncompleteSections() {
        var seen = new HashSet<BlockPos>();
        var scan = new PlacedScan(Blocks.STONE, pos -> {
            assertTrue(seen.add(pos));
            return pos.getX() >= 8;
        });
        var sections = new LevelChunkSection[] { section(Blocks.STONE) };
        var result = new Stock.Result();
        for (int step = 1; step <= 32; step++) {
            assertEquals(step == 32, scan.advance(sections, new ChunkPos(0, 0), -64, "world", result));
            assertEquals(step * 128, seen.size());
            if (step < 32) assertEquals("No matches in checked sources.", result.describe());
        }
        assertTrue(result.describe().contains("world near 8, -64, 0 (2048 placed)"));
    }

    @Test void shortlistKeepsStableTiesAndTotalsAfterReplacement() {
        var result = new Stock.Result();
        for (int i = 0; i < 10000; i++) result.record("slot" + i, 2, 0);
        result.record("slot0", 1, 0);
        result.record("slot9999", 10, 0);
        result.record("placed", 0, 12);
        assertEquals("20007 stored, 12 placed\n• slot9999 ×10\n• slot1 ×2\n• slot2 ×2\n• slot3 ×2"
            + "\n• slot4 ×2\n• slot5 ×2\n+ 9995 other locations", result.describe());
        result.remember("expired", 3, 86400000);
        for (int i = 0; i < 3; i++) {
            assertTrue(result.needsHistory());
            result.remember("old" + i, 3, 1);
        }
        assertFalse(result.needsHistory());
    }
}
