package dev.ctux.ynotfound;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.*;

final class Stock {
    static final String LOCATE = "ynotfound:locate";

    private record Source(String label, String dimension, BlockPos position, String playerName) {
        void appendTo(MutableComponent out) {
            if (playerName != null) {
                out.append(beamLink(playerName)).append(" (" + label + ")");
                return;
            }
            out.append(label);
            if (position != null) out.append(" ").append(beamLink(position.toShortString()));
        }

        private Component beamLink(String text) {
            String command = "/" + LOCATE + " " + dimension + " " + position.getX() + " "
                + position.getY() + " " + position.getZ();
            return Component.literal(text).withStyle(style -> style
                .withColor(0x79DEFF).withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                    Component.translatable("ynotfound.show_beam"))));
        }
    }

    static final class Result {
        private final boolean fluid;

        Result() { this(false); }
        Result(boolean fluid) { this.fluid = fluid; }

        private String quantity(long amount) {
            return fluid ? " " + amount + " mB" : " ×" + amount;
        }

        private record Hit(long stored, int placed) {}
        private final Map<Source, Hit> hits = new LinkedHashMap<>();
        private final List<String> history = new ArrayList<>();

        boolean needsHistory() { return history.size() < 3; }

        void remember(String source, long count, long age) {
            if (count > 0 && needsHistory() && age >= 0 && age < 86_400_000)
                history.add("\nLast seen " + age / 60_000 + "m ago: " + source + quantity(count));
        }

        void record(String source, long stored, int placed) {
            record(source, null, null, stored, placed);
        }

        void record(String label, String dimension, BlockPos pos, long stored, int placed) {
            if (stored > 0 || placed > 0)
                hits.put(new Source(label, dimension, pos == null ? null : pos.immutable(), null), new Hit(stored, placed));
        }

        void recordPlayer(String name, String label, String dimension, BlockPos pos, long stored) {
            if (stored > 0)
                hits.put(new Source(label, dimension, pos.immutable(), name), new Hit(stored, 0));
        }

        String describe() {
            return message().getString();
        }

        MutableComponent message() {
            var out = current();
            history.forEach(out::append);
            return out;
        }

        private MutableComponent current() {
            if (hits.isEmpty()) return Component.literal("No matches in checked sources.");
            long stored = 0, placed = 0;
            var top = new ArrayList<Map.Entry<Source, Hit>>(6);
            for (var entry : hits.entrySet()) {
                Hit hit = entry.getValue();
                stored += hit.stored;
                placed += hit.placed;
                // Insert after ties to preserve discovery order, including placed-only hits.
                int rank = top.size();
                while (rank > 0 && top.get(rank - 1).getValue().stored < hit.stored) rank--;
                if (rank == 6) continue;
                if (top.size() == 6) top.removeLast();
                top.add(rank, entry);
            }
            var out = Component.literal(fluid ? stored + " mB stored" : stored + " stored, " + placed + " placed");
            for (var entry : top) {
                Hit hit = entry.getValue();
                entry.getKey().appendTo(out.append("\n• "));
                if (hit.stored > 0) out.append(quantity(hit.stored));
                if (hit.placed > 0) out.append(" (" + hit.placed + " placed)");
            }
            if (hits.size() > 6) out.append("\n+ " + (hits.size()-6) + " other locations");
            return out;
        }
    }
}
