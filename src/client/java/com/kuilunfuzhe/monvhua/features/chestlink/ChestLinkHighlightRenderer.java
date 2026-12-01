package com.kuilunfuzhe.monvhua.features.chestlink;

import com.kuilunfuzhe.monvhua.item.chestlink.ChestLinkItems;
import com.kuilunfuzhe.monvhua.network.chestlink.ChestLinkMappingsS2CPacket;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.List;

public final class ChestLinkHighlightRenderer {
    private static final int RADIUS = 16;
    private static long lastScanTick = Long.MIN_VALUE;
    private static BlockPos lastCenter = BlockPos.ZERO;
    private static List<BlockPos> nearbyChests = List.of();
    private ChestLinkHighlightRenderer() {}
    public static void render(WorldRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) return;
        ItemStack stack = client.player.getMainHandItem();
        if (!stack.is(ChestLinkItems.CHEST_LINK)) return;
        Vec3 camera = context.camera().getPosition();
        VertexConsumer vertices = context.consumers().getBuffer(RenderType.lines());
        ChestLinkMappingsS2CPacket.Entry aimedMapping = null;
        if (client.hitResult instanceof BlockHitResult hit && client.level.getBlockState(hit.getBlockPos()).is(Blocks.CHEST)) {
            aimedMapping = ChestLinkClientState.findEntrance(client.level.dimension().location().toString(), hit.getBlockPos());
            if (aimedMapping != null) {
                drawBox(context, vertices, hit.getBlockPos(), camera, 1.0f, 0.75f, 0.1f);
                BlockPos source = new BlockPos(aimedMapping.sourceX(), aimedMapping.sourceY(), aimedMapping.sourceZ());
                if (aimedMapping.sourceDimension().equals(client.level.dimension().location().toString())
                        && client.level.hasChunk(source.getX() >> 4, source.getZ() >> 4)
                        && client.level.getBlockState(source).is(Blocks.CHEST)) {
                    drawBox(context, vertices, source, camera, 0.75f, 0.2f, 1.0f);
                }
            }
        }
        if (!com.kuilunfuzhe.monvhua.item.chestlink.ChestLinkItem.isHighlightEnabled(stack)) return;
        BlockPos center = client.player.blockPosition();
        long tick = client.level.getGameTime();
        if (!center.equals(lastCenter) || tick - lastScanTick >= 5L) {
            refresh(client, center, tick);
        }
        for (BlockPos pos : nearbyChests) {
            ShapeRenderer.renderLineBox(context.matrixStack(), vertices,
                    pos.getX() - camera.x + 0.03, pos.getY() - camera.y + 0.03, pos.getZ() - camera.z + 0.03,
                    pos.getX() - camera.x + 0.97, pos.getY() - camera.y + 0.97, pos.getZ() - camera.z + 0.97,
                    0.2f, 1.0f, 0.9f, 1.0f);
        }
        BlockPos bound = ChestLinkClientState.source();
        if (bound != null && ChestLinkClientState.sourceDimension().equals(client.level.dimension().location().toString())
                && client.level.hasChunk(bound.getX() >> 4, bound.getZ() >> 4)) {
            ShapeRenderer.renderLineBox(context.matrixStack(), vertices,
                    bound.getX() - camera.x + 0.01, bound.getY() - camera.y + 0.01, bound.getZ() - camera.z + 0.01,
                    bound.getX() - camera.x + 0.99, bound.getY() - camera.y + 0.99, bound.getZ() - camera.z + 0.99,
                    1.0f, 0.8f, 0.1f, 1.0f);
        }
    }

    private static void drawBox(WorldRenderContext context, VertexConsumer vertices, BlockPos pos, Vec3 camera, float red, float green, float blue) {
        ShapeRenderer.renderLineBox(context.matrixStack(), vertices,
                pos.getX() - camera.x + 0.01, pos.getY() - camera.y + 0.01, pos.getZ() - camera.z + 0.01,
                pos.getX() - camera.x + 0.99, pos.getY() - camera.y + 0.99, pos.getZ() - camera.z + 0.99,
                red, green, blue, 1.0f);
    }

    private static void refresh(Minecraft client, BlockPos center, long tick) {
        List<BlockPos> found = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = center.getX() - RADIUS; x <= center.getX() + RADIUS; x++) {
            for (int z = center.getZ() - RADIUS; z <= center.getZ() + RADIUS; z++) {
                if (!client.level.hasChunk(x >> 4, z >> 4)) continue;
                for (int y = Math.max(client.level.getMinY(), center.getY() - RADIUS); y <= Math.min(client.level.getMaxY(), center.getY() + RADIUS); y++) {
                    int dx = x - center.getX(), dy = y - center.getY(), dz = z - center.getZ();
                    if (dx * dx + dy * dy + dz * dz > RADIUS * RADIUS) continue;
                    pos.set(x, y, z);
                    if (client.level.getBlockState(pos).is(Blocks.CHEST)) found.add(pos.immutable());
                }
            }
        }
        nearbyChests = List.copyOf(found);
        lastCenter = center.immutable();
        lastScanTick = tick;
    }
}
