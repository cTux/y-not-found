package dev.ctux.ynotfound;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.util.FormattedCharSequence;

public final class ChatIcons {
    // The chat renderer reuses wrapped lines between frames. Rewrapping creates new identities.
    private static final Set<FormattedCharSequence> plainLines =
        Collections.newSetFromMap(new IdentityHashMap<>());

    public static void draw(GuiGraphics graphics, Font font, FormattedCharSequence line, int x, int y) {
        if (plainLines.contains(line)) return;
        int[] position = {0};
        boolean[] hasIcon = {false};
        line.accept((index, style, code) -> {
            int before = position[0]++;
            if (code != ChatItems.MARKER || !ChatItems.FONT.equals(style.getFont())) return true;
            var hover = style.getHoverEvent();
            var item = hover == null ? null : hover.getValue(HoverEvent.Action.SHOW_ITEM);
            if (item == null) return true;
            hasIcon[0] = true;
            // Measure the visible prefix after wrapping and bidirectional reordering.
            FormattedCharSequence prefix = sink -> {
                int[] remaining = {before};
                return line.accept((i, s, c) -> remaining[0]-- > 0 && sink.accept(i, s, c));
            };
            var pose = graphics.pose();
            pose.pushPose();
            try {
                pose.translate(x + font.getSplitter().stringWidth(prefix), y, 0);
                pose.scale(0.5f, 0.5f, 1);
                graphics.renderFakeItem(item.getItemStack(), 0, 0);
            } finally {
                pose.popPose();
            }
            return true;
        });
        if (!hasIcon[0]) {
            if (plainLines.size() >= 256) plainLines.clear();
            plainLines.add(line);
        }
    }
}
