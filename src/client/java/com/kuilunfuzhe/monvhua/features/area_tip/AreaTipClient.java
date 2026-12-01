package com.kuilunfuzhe.monvhua.features.area_tip;

import com.kuilunfuzhe.monvhua.features.gravity.GravityAreaSpec;
import com.kuilunfuzhe.monvhua.features.textarea.TextAreaHudClient;
import com.kuilunfuzhe.monvhua.features.textarea.TextAreaResourceSyncClient;
import com.kuilunfuzhe.monvhua.features.textarea.TextGroupEditFragment;
import com.kuilunfuzhe.monvhua.item.area_tip.AreaTipItems;
import com.kuilunfuzhe.monvhua.item.config.AreaTipConfig;
import com.kuilunfuzhe.monvhua.network.SafeClientNetworking;
import com.kuilunfuzhe.monvhua.network.area_tip.AreaTipPackets;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class AreaTipClient {
    private static final double PREVIEW_REACH = 96.0D;
    private static final long AXIOM_RENDER_KEEPALIVE_MS = 750L;
    private static final List<AreaView> AREAS = new ArrayList<>();
    private static boolean previewVisible;
    private static boolean lastUsePressed;
    private static boolean lastAttackPressed;
    private static UUID axiomRenderGroupId;
    private static long axiomRenderUntilMs;
    private static long areasRevision;
    private static long configRevision;

    private AreaTipClient() {
    }

    public static void initialize() {
        ClientTickEvents.END_CLIENT_TICK.register(AreaTipClient::tick);
        ClientPlayNetworking.registerGlobalReceiver(AreaTipPackets.ConfigS2C.ID, (packet, context) ->
                context.client().execute(() -> {
                    AreaTipConfig config = AreaTipConfig.fromJson(packet.json());
                    AreaTipConfig.syncInstance(config);
                    configRevision++;
                    TextAreaResourceSyncClient.requestMissingResources(backgrounds(config));
                    TextAreaHudClient.resetPlayback();
                    if (context.client().screen instanceof AreaTipConfigScreen screen) {
                        screen.receiveConfig(config);
                    }
                    TextGroupEditFragment.receiveActiveConfig(config);
                }));
        ClientPlayNetworking.registerGlobalReceiver(AreaTipPackets.FullSyncS2C.ID, (packet, context) ->
                context.client().execute(() -> {
                    AREAS.clear();
                    for (AreaTipPackets.AreaData area : packet.areas()) {
                        AREAS.add(AreaView.fromPacket(area));
                    }
                    areasRevision++;
                }));
        ClientPlayNetworking.registerGlobalReceiver(AreaTipPackets.AreaUpdateS2C.ID, (packet, context) ->
                context.client().execute(() -> {
                    AREAS.removeIf(area -> area.id().equals(packet.area().id()));
                    AREAS.add(AreaView.fromPacket(packet.area()));
                    areasRevision++;
                }));
    }

    public static boolean isHoldingAreaTipStick(Minecraft client) {
        return client.player != null && client.player.getMainHandItem().getItem() == AreaTipItems.AREA_TIP_STICK;
    }

    public static List<AreaView> areas() {
        return List.copyOf(AREAS);
    }

    public static List<AreaView> areasForGroup(UUID groupId) {
        if (groupId == null) {
            return List.of();
        }
        return AREAS.stream()
                .filter(area -> groupId.equals(area.groupId()))
                .toList();
    }

    public static long areasRevision() {
        return areasRevision;
    }

    public static long configRevision() {
        return configRevision;
    }

    public static void keepAxiomGroupVisible(UUID groupId) {
        axiomRenderGroupId = groupId;
        axiomRenderUntilMs = System.currentTimeMillis() + AXIOM_RENDER_KEEPALIVE_MS;
    }

    public static UUID axiomRenderGroupId() {
        return System.currentTimeMillis() <= axiomRenderUntilMs ? axiomRenderGroupId : null;
    }

    public static boolean previewVisible() {
        return previewVisible;
    }

    public static BlockPos previewCenter(Minecraft client) {
        return previewVisible ? targetBlock(client) : null;
    }

    public static AreaTipConfig.GroupConfig currentGroup() {
        return AreaTipConfig.getInstance().selectedGroup().orElse(null);
    }

    public static int colorFor(UUID groupId, int fallbackColor) {
        return AreaTipConfig.getInstance().findGroup(groupId)
                .map(group -> group.color)
                .orElse(fallbackColor);
    }

    public static void sendConfigUpdate(AreaTipConfig config) {
        configRevision++;
        SafeClientNetworking.send(new AreaTipPackets.UpdateConfigC2S(config.toJson()));
    }

    public static void requestSync() {
        SafeClientNetworking.send(new AreaTipPackets.RequestConfigC2S());
        SafeClientNetworking.send(new AreaTipPackets.RequestAreasC2S());
    }

    private static Set<String> backgrounds(AreaTipConfig config) {
        Set<String> backgrounds = new LinkedHashSet<>();
        if (config == null || config.groups == null) {
            return backgrounds;
        }
        for (AreaTipConfig.GroupConfig group : config.groups) {
            if (group == null || group.hudTexts == null) {
                continue;
            }
            for (AreaTipConfig.HudTextEntry entry : group.hudTexts) {
                if (entry != null && entry.background != null && !entry.background.isBlank()) {
                    backgrounds.add(entry.background);
                }
            }
        }
        return backgrounds;
    }

    public static boolean placeCurrentGroupBounds(BlockPos min, BlockPos max) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || min == null || max == null) {
            return false;
        }
        AreaTipConfig.GroupConfig group = currentGroup();
        if (group == null) {
            client.player.displayClientMessage(Component.literal("\u00a7cNo area tip group configured"), true);
            return false;
        }
        SafeClientNetworking.send(new AreaTipPackets.PlaceBoundsC2S(group.uuid(), min, max, group.color));
        client.player.displayClientMessage(Component.literal("\u00a7ePlacing area tip from Axiom selection"), true);
        return true;
    }

    public static boolean placeCurrentGroupSelection(List<BlockPos> blocks) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || blocks == null || blocks.isEmpty()) {
            return false;
        }
        AreaTipConfig.GroupConfig group = currentGroup();
        if (group == null) {
            client.player.displayClientMessage(Component.literal("\u00a7cNo area tip group configured"), true);
            return false;
        }
        SafeClientNetworking.send(new AreaTipPackets.PlaceSelectionC2S(group.uuid(), blocks, group.color));
        client.player.displayClientMessage(Component.literal("\u00a7eFilling " + blocks.size() + " Axiom selected block(s)"), true);
        return true;
    }

    public static boolean placeSelectionChunk(UUID batchId, UUID groupId, BlockPos min, BlockPos max,
                                              int chunkIndex, int totalChunks, int totalBlocks,
                                              List<BlockPos> blocks, int color) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || batchId == null || groupId == null || min == null || max == null || blocks == null || blocks.isEmpty()) {
            return false;
        }
        SafeClientNetworking.send(new AreaTipPackets.PlaceSelectionChunkC2S(
                batchId,
                groupId,
                min,
                max,
                chunkIndex,
                totalChunks,
                totalBlocks,
                blocks,
                color
        ));
        return true;
    }

    public static boolean deleteCurrentGroupBounds(BlockPos min, BlockPos max) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || min == null || max == null) {
            return false;
        }
        AreaTipConfig.GroupConfig group = currentGroup();
        if (group == null) {
            client.player.displayClientMessage(Component.literal("\u00a7cNo area tip group configured"), true);
            return false;
        }
        SafeClientNetworking.send(new AreaTipPackets.DeleteBoundsC2S(group.uuid(), min, max));
        client.player.displayClientMessage(Component.literal("\u00a7eDeleting area tip ranges in Axiom selection"), true);
        return true;
    }

    public static boolean deleteCurrentGroupSelection(List<BlockPos> blocks) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || blocks == null || blocks.isEmpty()) {
            return false;
        }
        AreaTipConfig.GroupConfig group = currentGroup();
        if (group == null) {
            client.player.displayClientMessage(Component.literal("\u00a7cNo area tip group configured"), true);
            return false;
        }
        SafeClientNetworking.send(new AreaTipPackets.DeleteSelectionC2S(group.uuid(), blocks));
        client.player.displayClientMessage(Component.literal("\u00a7eDeleting " + blocks.size() + " selected text block(s)"), true);
        return true;
    }

    private static void tick(Minecraft client) {
        if (client.player == null || !isHoldingAreaTipStick(client)) {
            previewVisible = false;
            resetKeys();
            return;
        }
        if (client.screen != null) {
            resetKeys();
            return;
        }

        boolean usePressed = client.options.keyUse.isDown();
        boolean attackPressed = client.options.keyAttack.isDown();
        if (usePressed && !lastUsePressed) {
            handleUse(client);
            client.options.keyUse.setDown(false);
        }
        if (attackPressed && !lastAttackPressed) {
            if (previewVisible) {
                previewVisible = false;
                client.player.displayClientMessage(Component.literal("\u00a7eArea tip preview cancelled"), true);
            }
            client.options.keyAttack.setDown(false);
        }
        lastUsePressed = usePressed;
        lastAttackPressed = attackPressed;
    }

    private static void handleUse(Minecraft client) {
        if (client.player == null) {
            return;
        }
        if (client.player.isShiftKeyDown()) {
            requestSync();
            client.setScreen(new AreaTipConfigScreen());
            return;
        }

        BlockPos center = targetBlock(client);
        if (center == null) {
            return;
        }
        AreaTipConfig.GroupConfig group = currentGroup();
        if (group == null) {
            client.player.displayClientMessage(Component.literal("\u00a7cNo area tip group configured"), true);
            return;
        }
        if (!previewVisible) {
            previewVisible = true;
            client.player.displayClientMessage(Component.literal("\u00a7eArea tip preview"), true);
            return;
        }
        GravityAreaSpec spec = group.spec();
        SafeClientNetworking.send(new AreaTipPackets.PlaceAreaC2S(
                group.uuid(),
                center,
                spec.shape().ordinal(),
                spec.half().ordinal(),
                spec.sizeX(),
                spec.sizeY(),
                spec.sizeZ(),
                group.color
        ));
    }

    private static BlockPos targetBlock(Minecraft client) {
        if (client.player == null) {
            return null;
        }
        HitResult hit = client.player.pick(PREVIEW_REACH, 0.0F, false);
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            return blockHit.getBlockPos().immutable();
        }
        return null;
    }

    private static void resetKeys() {
        lastUsePressed = false;
        lastAttackPressed = false;
    }

    public static boolean isF2(int keyCode) {
        return keyCode == GLFW.GLFW_KEY_F2;
    }

    public record AreaView(UUID id, UUID groupId, BlockPos center, GravityAreaSpec spec, int color,
                           BlockPos min, BlockPos max, List<BlockPos> blocks) {
        public AreaView {
            center = center == null ? BlockPos.ZERO : center.immutable();
            spec = spec == null ? new GravityAreaSpec(GravityAreaSpec.Shape.BOX, GravityAreaSpec.Half.FULL, 1, 1, 1) : spec;
            blocks = sanitizeBlocks(blocks);
            if (min != null && max != null) {
                BlockPos fixedMin = new BlockPos(
                        Math.min(min.getX(), max.getX()),
                        Math.min(min.getY(), max.getY()),
                        Math.min(min.getZ(), max.getZ())
                );
                BlockPos fixedMax = new BlockPos(
                        Math.max(min.getX(), max.getX()),
                        Math.max(min.getY(), max.getY()),
                        Math.max(min.getZ(), max.getZ())
                );
                min = fixedMin.immutable();
                max = fixedMax.immutable();
            } else {
                min = null;
                max = null;
            }
            if (!blocks.isEmpty() && (min == null || max == null)) {
                min = minOf(blocks);
                max = maxOf(blocks);
            }
        }

        private static AreaView fromPacket(AreaTipPackets.AreaData data) {
            return new AreaView(
                    data.id(),
                    data.groupId(),
                    data.center(),
                    new GravityAreaSpec(
                            GravityAreaSpec.Shape.byId(data.shape()),
                            GravityAreaSpec.Half.byId(data.half()),
                            data.sizeX(),
                            data.sizeY(),
                            data.sizeZ()
                    ),
                    data.color(),
                    data.min(),
                    data.max(),
                    data.blocks()
            );
        }

        public List<BlockPos> coveredBlocks() {
            if (!blocks.isEmpty()) {
                return blocks;
            }
            if (hasExactBounds()) {
                return List.of();
            }
            return spec.coveredBlocks(center);
        }

        public boolean hasExactBounds() {
            return min != null && max != null;
        }

        public boolean hasExplicitBlocks() {
            return !blocks.isEmpty();
        }

        public boolean containsBlock(BlockPos block) {
            if (block == null) {
                return false;
            }
            if (hasExplicitBlocks()) {
                return blocks.contains(block);
            }
            if (hasExactBounds()) {
                return block.getX() >= min.getX() && block.getX() <= max.getX()
                        && block.getY() >= min.getY() && block.getY() <= max.getY()
                        && block.getZ() >= min.getZ() && block.getZ() <= max.getZ();
            }
            return spec.containsBlock(center, block);
        }

        public int approximateBlockCount() {
            if (hasExplicitBlocks()) {
                return blocks.size();
            }
            BlockPos min = minBlock();
            BlockPos max = maxBlock();
            return Math.max(0, max.getX() - min.getX() + 1)
                    * Math.max(0, max.getY() - min.getY() + 1)
                    * Math.max(0, max.getZ() - min.getZ() + 1);
        }

        public BlockPos minBlock() {
            if (min != null) {
                return min;
            }
            if (!blocks.isEmpty()) {
                return minOf(blocks);
            }
            GravityAreaSpec.Bounds bounds = spec.bounds(center);
            return new BlockPos(bounds.minX(), bounds.minY(), bounds.minZ());
        }

        public BlockPos maxBlock() {
            if (max != null) {
                return max;
            }
            if (!blocks.isEmpty()) {
                return maxOf(blocks);
            }
            GravityAreaSpec.Bounds bounds = spec.bounds(center);
            return new BlockPos(bounds.maxX(), bounds.maxY(), bounds.maxZ());
        }

        public String boundsText() {
            BlockPos min = minBlock();
            BlockPos max = maxBlock();
            String prefix = hasExplicitBlocks() ? blocks.size() + " blocks  " : "";
            return prefix + min.getX() + "," + min.getY() + "," + min.getZ()
                    + " -> " + max.getX() + "," + max.getY() + "," + max.getZ();
        }

        private static List<BlockPos> sanitizeBlocks(List<BlockPos> blocks) {
            if (blocks == null || blocks.isEmpty()) {
                return List.of();
            }
            LinkedHashSet<BlockPos> sanitized = new LinkedHashSet<>();
            for (BlockPos block : blocks) {
                if (block == null) {
                    continue;
                }
                sanitized.add(block.immutable());
                if (sanitized.size() >= GravityAreaSpec.MAX_RENDER_BLOCKS) {
                    break;
                }
            }
            return List.copyOf(sanitized);
        }

        private static BlockPos minOf(List<BlockPos> blocks) {
            int x = Integer.MAX_VALUE;
            int y = Integer.MAX_VALUE;
            int z = Integer.MAX_VALUE;
            for (BlockPos block : blocks) {
                x = Math.min(x, block.getX());
                y = Math.min(y, block.getY());
                z = Math.min(z, block.getZ());
            }
            return new BlockPos(x, y, z);
        }

        private static BlockPos maxOf(List<BlockPos> blocks) {
            int x = Integer.MIN_VALUE;
            int y = Integer.MIN_VALUE;
            int z = Integer.MIN_VALUE;
            for (BlockPos block : blocks) {
                x = Math.max(x, block.getX());
                y = Math.max(y, block.getY());
                z = Math.max(z, block.getZ());
            }
            return new BlockPos(x, y, z);
        }
    }
}
