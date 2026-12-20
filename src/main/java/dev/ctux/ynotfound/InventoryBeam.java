package dev.ctux.ynotfound;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = "ynotfound", value = Dist.CLIENT)
public final class InventoryBeam {
    private record Target(ResourceLocation dimension, BlockPos pos) {}
    private static final Map<Target, Long> beams = new LinkedHashMap<>();

    @SubscribeEvent
    public static void register(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(Stock.LOCATE)
            .then(Commands.argument("dimension", ResourceLocationArgument.id())
                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                    .executes(ctx -> show(ResourceLocationArgument.getId(ctx, "dimension"),
                        BlockPosArgument.getBlockPos(ctx, "pos"))))));
    }

    private static int show(ResourceLocation dimension, BlockPos pos) {
        var client = Minecraft.getInstance();
        if (client.level == null) return 0;
        if (!client.level.dimension().location().equals(dimension)) {
            client.gui.getChat().addMessage(Component.translatable("ynotfound.other_dimension", dimension.toString()));
            return 0;
        }
        beams.put(new Target(dimension, pos), Util.getMillis() + 15_000);
        if (client.screen instanceof ChatScreen) client.setScreen(null);
        return 1;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        beams.clear();
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (beams.isEmpty() || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        long now = Util.getMillis();
        beams.values().removeIf(expiry -> expiry <= now);
        var client = Minecraft.getInstance();
        if (client.level == null || beams.isEmpty()) return;
        var camera = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        var buffers = client.renderBuffers().bufferSource();
        double phase = (System.currentTimeMillis() % 1000) / 1000.0;
        float alpha = 0.35f + 0.65f * (0.5f - 0.5f * (float) Math.cos(phase * Math.PI * 2));
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        for (var target : beams.keySet()) {
            if (!target.dimension.equals(client.level.dimension().location())) continue;
            var pos = target.pos;
            int top = Math.max(client.level.getMaxBuildHeight(),
                pos.getY() + 1 + Math.max(1, client.options.renderDistance().get()) * 16);
            LevelRenderer.addChainedFilledBoxVertices(pose, buffers.getBuffer(BeamType.BEAM),
                pos.getX() + 0.4, pos.getY() + 1, pos.getZ() + 0.4,
                pos.getX() + 0.6, top, pos.getZ() + 0.6, 1f, 0.15f, 0.15f, alpha);
            // Each triangle strip must end before the next beam starts.
            buffers.endBatch(BeamType.BEAM);
        }
        pose.popPose();
    }

    // Match AE2 Crafting Time's through-wall beam without requiring AE2 on the client.
    private static final class BeamType extends RenderType {
        static final RenderType BEAM = create("ynotfound_beam", DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.TRIANGLE_STRIP, 1536, false, true, CompositeState.builder()
                .setShaderState(POSITION_COLOR_SHADER).setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                .setCullState(NO_CULL).setDepthTestState(NO_DEPTH_TEST).setWriteMaskState(COLOR_WRITE)
                .createCompositeState(false));

        private BeamType() {
            super("ynotfound_beam", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.TRIANGLE_STRIP,
                1536, false, true, () -> {}, () -> {});
        }
    }
}
