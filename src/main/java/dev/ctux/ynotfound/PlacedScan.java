package dev.ctux.ynotfound;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;

// Skip absent palettes together, but yield during expensive per-position permission checks.
final class PlacedScan {
    private final Predicate<BlockState> matches;
    private final Predicate<BlockPos> boundary;
    private int section, offset, count;
    private BlockPos first;

    PlacedScan(Block block, Predicate<BlockPos> boundary) {
        this.matches = state -> state.is(block);
        this.boundary = boundary;
    }

    boolean advance(LevelChunkSection[] sections, ChunkPos chunk, int minY, String dimension, Stock.Result result) {
        int limit = Math.min(section + 24, sections.length);
        while (section < limit) {
            var slice = sections[section];
            if (offset == 0 && !slice.maybeHas(matches)) {
                section++;
                continue;
            }
            int checks = 0;
            while (offset < 4096) {
                int index = offset++;
                int y = index >> 8, x = (index >> 4) & 15, z = index & 15;
                if (!matches.test(slice.getBlockState(x, y, z))) continue;
                if (boundary != null || first == null) {
                    var pos = new BlockPos(chunk.getMinBlockX() + x, minY + section * 16 + y, chunk.getMinBlockZ() + z);
                    if (boundary == null || boundary.test(pos)) {
                        if (first == null) first = pos;
                        count++;
                    }
                    if (boundary != null && ++checks == 128 && offset < 4096) return false;
                } else count++;
            }
            if (count > 0) result.record(dimension + " near", dimension, first, 0, count);
            section++;
            offset = count = 0;
            first = null;
            break;
        }
        return section == sections.length;
    }
}
