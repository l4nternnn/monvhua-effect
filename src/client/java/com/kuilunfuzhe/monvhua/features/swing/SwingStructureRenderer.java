package com.kuilunfuzhe.monvhua.features.swing;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;

/** Dedicated renderer for captured swing blocks, independent of vanilla chunk meshes. */
public final class SwingStructureRenderer {
    private static final Map<SwingStructure, Map<BlockPos, CachedParts>> CACHE = new WeakHashMap<>();
    private static long modelBuilds;
    private static long lastRenderNanos;
    private record CachedParts(BlockStateModel model, List<BlockModelPart> parts) { }
    public static long modelBuilds() { return modelBuilds; }
    public static void initialize() {
        net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) ->
                dispatcher.register(net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal("monvhua-swing-render-stats")
                        .executes(context -> {
                            context.getSource().sendFeedback(net.minecraft.network.chat.Component.literal("Swing structures=" + CACHE.size()
                                    + " modelBuilds=" + modelBuilds + " lastRenderUs=" + lastRenderNanos / 1000));
                            return 1;
                        })));
    }
    private SwingStructureRenderer() {
    }

    public static void render(SwingEntityRenderer.State state, PoseStack matrices,
                              MultiBufferSource vertices, int fallbackLight) {
        Minecraft client = Minecraft.getInstance();
        if (state.world == null) return;
        long started = System.nanoTime();
        SwingStructureSpace space = new SwingStructureSpace(state.structure, state.pivot, state.angle, state.z);
        SwingRenderWorld localWorld = new SwingRenderWorld(space, state.world);
        Map<BlockPos, CachedParts> models = CACHE.computeIfAbsent(state.structure, ignored -> new HashMap<>());
        matrices.pushPose();
        matrices.mulPose((state.z ? Axis.ZP : Axis.XP).rotation(state.angle));
        for (SwingBlock block : state.structure.blocks()) {
            matrices.pushPose();
            matrices.translate(block.localPos().getX() - .5, block.localPos().getY() - .5,
                    block.localPos().getZ() - .5);
            var manager = client.getBlockRenderer();
            if (block.state().getRenderShape() == RenderShape.MODEL) {
                var model = manager.getBlockModel(block.state());
                CachedParts cached = models.get(block.localPos());
                // Model identity changes on resource reload, releasing the old resource's parts.
                if (cached == null || cached.model() != model) {
                    cached = new CachedParts(model, List.copyOf(model.collectParts(RandomSource.create(block.state().getSeed(block.localPos())))));
                    models.put(block.localPos(), cached);
                    modelBuilds++;
                }
                manager.renderBatched(block.state(), block.localPos(), localWorld, matrices,
                        vertices.getBuffer(ItemBlockRenderTypes.getMovingBlockRenderType(block.state())), true, cached.parts());
            } else {
                int light = LevelRenderer.getLightColor(state.world, BlockPos.containing(space.toWorld(Vec3.atLowerCornerOf(block.localPos()))));
                manager.renderSingleBlock(block.state(), matrices, vertices, light, OverlayTexture.NO_OVERLAY);
            }
            matrices.popPose();
        }
        matrices.popPose();
        lastRenderNanos = System.nanoTime() - started;
    }
}
