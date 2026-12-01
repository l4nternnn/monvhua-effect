package com.kuilunfuzhe.monvhua.features.gravity;

import com.kuilunfuzhe.monvhua.entity.ModEntities;
import com.kuilunfuzhe.monvhua.features.swing.SwingEntityRenderer;
import com.kuilunfuzhe.monvhua.features.binding.PlayerBindingClient;
import com.kuilunfuzhe.monvhua.gui.CombinedConfigScreen;
import com.kuilunfuzhe.monvhua.item.config.GravityConfig;
import com.kuilunfuzhe.monvhua.item.gravity.GravityItems;
import com.kuilunfuzhe.monvhua.network.SafeClientNetworking;
import com.kuilunfuzhe.monvhua.features.gravity.network.GravityPackets;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWScrollCallbackI;

public final class GravityClient {
    private static final double MULTIPLIER_STEP = 0.1D;
    private static final int BLOCK_GROUP_MIN_STAGE = 6;
    private static double selectedGravity = GravityMagic.DEFAULT_GRAVITY;
    private static double energy = 100.0D;
    private static double maxEnergy = 100.0D;
    private static int currentStage = 1;
    private static String quakeDirection = "";
    private static int quakeTicks = 0;
    private static int quakeMaxTicks = 0;
    private static int quakeAge = 0;
    private static GLFWScrollCallbackI previousScrollCallback;
    private static boolean scrollCallbackRegistered = false;

    private GravityClient() {
    }

    public static void initialize() {
        EntityRendererRegistry.register(ModEntities.GRAVITY_BLOCK, GravityBlockEntityRenderer::new);
        EntityRendererRegistry.register(ModEntities.SWING, SwingEntityRenderer::new);
        com.kuilunfuzhe.monvhua.features.swing.SwingStructureRenderer.initialize();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!scrollCallbackRegistered && client.getWindow() != null) {
                registerScrollCallback(client);
            }
            GravityMagic.tickClientSyncedAreaGravity();
            GravityMagic.resetInvertedPlayerIfInactive(client.player);
            SurfaceGravityClientEngine.tick(client);
            GravityExtractPoseClientState.tick();
            tickQuakeHint();
            GravityDebugClient.tick(client);
        });
        HudRenderCallback.EVENT.register(GravityClient::renderHud);
        ClientPlayNetworking.registerGlobalReceiver(GravityPackets.AreaGravityS2C.ID, (packet, context) -> {
            context.client().execute(() -> {
                Minecraft client = Minecraft.getInstance();
                if (client.level != null) {
                    GravityMagic.addClientSyncedAreaGravity(
                            packet.id(),
                            client.level.dimension(),
                            packet.center(),
                            new GravityAreaSpec(
                                    GravityAreaSpec.Shape.byId(packet.shape()),
                                    GravityAreaSpec.Half.byId(packet.half()),
                                    packet.sizeX(),
                                    packet.sizeY(),
                                    packet.sizeZ()
                            ),
                            packet.ticks(),
                            packet.gravity()
                    );
                    scheduleAreaRerender(client, packet.center(), Math.max(packet.sizeX(), Math.max(packet.sizeY(), packet.sizeZ())));
                }
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(GravityPackets.ClearAreaGravityS2C.ID, (packet, context) -> {
            context.client().execute(() -> {
                Minecraft client = Minecraft.getInstance();
                if (client.level != null) {
                    GravityMagic.clearClientSyncedAreaGravity(
                            packet.id(),
                            client.level.dimension(),
                            packet.all()
                    );
                    if (packet.all()) {
                        client.levelRenderer.allChanged();
                    } else {
                        scheduleAreaRerender(client, packet.center(), packet.extent());
                    }
                    GravityMagic.resetInvertedPlayerIfInactive(client.player);
                }
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(GravityPackets.EntityGravityS2C.ID, (packet, context) -> {
            context.client().execute(() -> {
                Minecraft client = Minecraft.getInstance();
                if (client.level == null) {
                    return;
                }
                Entity entity = client.level.getEntity(packet.entityId());
                if (entity == null) {
                    return;
                }
                GravityMagic.setClientDirectedEntityGravity(entity,
                        new Vec3(packet.directionX(), packet.directionY(), packet.directionZ()),
                        packet.force(),
                        packet.ticks());
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(GravityPackets.ConfigS2C.ID, (packet, context) -> {
            context.client().execute(() -> {
                GravityConfig config = GravityConfig.fromJson(packet.json());
                GravityConfig.syncInstance(config);
                CombinedConfigScreen.receiveGravityConfig(config);
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(GravityPackets.EnergyS2C.ID, (packet, context) ->
                context.client().execute(() -> {
                    energy = packet.energy();
                    maxEnergy = Math.max(1.0D, packet.maxEnergy());
                }));
        ClientPlayNetworking.registerGlobalReceiver(GravityPackets.LogicModeS2C.ID, (packet, context) ->
                context.client().execute(() -> {
                    Minecraft client = Minecraft.getInstance();
                    if (client.player != null) {
                        GravityMagic.setClientSurfaceLogicMode(client.player, packet.surfaceMode());
                    }
                }));
        ClientPlayNetworking.registerGlobalReceiver(GravityPackets.SurfaceGravityS2C.ID, (packet, context) ->
                context.client().execute(() -> {
                    Minecraft client = Minecraft.getInstance();
                    if (client.player == null || client.level == null) {
                        return;
                    }
                    Entity entity = packet.entityId() == client.player.getId()
                            ? client.player
                            : client.level.getEntity(packet.entityId());
                    if (entity == null) {
                        return;
                    }
                    int ordinal = packet.directionOrdinal();
                    Direction direction = ordinal >= 0 && ordinal < Direction.values().length ? Direction.values()[ordinal] : null;
                    Vec3 anchor = direction == null ? null : new Vec3(packet.anchorX(), packet.anchorY(), packet.anchorZ());
                    GravityMagic.setClientSurfaceGravity(entity, direction, anchor);
                    if (direction != null) {
                        GravityMagic.setSurfaceLookSnapshot(entity, packet.localYaw(), packet.localPitch());
                    }
                }));
        ClientPlayNetworking.registerGlobalReceiver(GravityPackets.SurfaceLookS2C.ID, (packet, context) ->
                context.client().execute(() -> {
                    Minecraft client = Minecraft.getInstance();
                    if (client.player == null || client.level == null) {
                        return;
                    }
                    Entity entity = packet.entityId() == client.player.getId()
                            ? client.player
                            : client.level.getEntity(packet.entityId());
                    if (entity != null && GravityMagic.getSurfaceGravityDirection(entity) != null) {
                        GravityMagic.setSurfaceLookSnapshot(entity, packet.localYaw(), packet.localPitch());
                    }
                }));
        ClientPlayNetworking.registerGlobalReceiver(GravityPackets.ExtractPoseS2C.ID, (packet, context) ->
                context.client().execute(() -> GravityExtractPoseClientState.set(packet.entityId(), packet.ticks())));
        ClientPlayNetworking.registerGlobalReceiver(GravityPackets.QuakeHintS2C.ID, (packet, context) ->
                context.client().execute(() -> showQuakeHint(packet.direction(), packet.ticks())));
    }

    private static void scheduleAreaRerender(Minecraft client, net.minecraft.core.BlockPos center, int extent) {
        client.levelRenderer.setBlocksDirty(
                center.getX() - extent,
                center.getY() - extent,
                center.getZ() - extent,
                center.getX() + extent,
                center.getY() + extent,
                center.getZ() + extent
        );
    }

    private static void registerScrollCallback(Minecraft client) {
        long window = client.getWindow().getWindow();
        previousScrollCallback = GLFW.glfwSetScrollCallback(window, (handle, xOffset, yOffset) -> {
            if (isCtrlDown(client) && PlayerBindingClient.handleScroll(yOffset)) {
                return;
            }
            if (handleGravityScroll(yOffset)) {
                return;
            }
            if (previousScrollCallback != null) {
                previousScrollCallback.invoke(handle, xOffset, yOffset);
            }
        });
        scrollCallbackRegistered = true;
    }

    private static boolean handleGravityScroll(double yOffset) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.screen != null) return false;
        if (client.player.getMainHandItem().getItem() != GravityItems.GRAVITY_WAND) return false;
        if (GravityMagic.isSurfaceLogicMode(client.player)) return false;
        if (!isCtrlDown(client)) return false;

        double baseMultiplier = GravityMagic.gravityMultiplier(currentTargetGravity(client));
        selectedGravity = clampGravityForCurrentStage(GravityMagic.gravityFromMultiplier(baseMultiplier + (yOffset > 0 ? MULTIPLIER_STEP : -MULTIPLIER_STEP)));
        int entityId = targetEntityId(client);
        SafeClientNetworking.send(new GravityPackets.AdjustGravityC2S(entityId, selectedGravity));
        return true;
    }

    public static void setCurrentStage(int stage) {
        currentStage = Math.clamp(stage, 1, 7);
        selectedGravity = clampGravityForCurrentStage(selectedGravity);
    }

    private static double clampGravityForCurrentStage(double gravity) {
        double maxForce = GravityMagic.gravityFromMultiplier(GravityConfig.getInstance().getMaxForce(currentStage));
        return Math.clamp(GravityMagic.clampGravity(gravity), GravityMagic.MIN_GRAVITY, Math.max(GravityMagic.MIN_GRAVITY, maxForce));
    }

    public static boolean onMouseClicked(int button, int mods) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.screen != null) {
            return false;
        }
        if (client.player.getMainHandItem().getItem() != GravityItems.GRAVITY_WAND) {
            return false;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_MIDDLE || !isCtrlDown(client, mods)) {
            return false;
        }
        if (currentStage < BLOCK_GROUP_MIN_STAGE) {
            client.player.displayClientMessage(Component.literal("\u00a7c[Gravity] Block gathering unlocks at stage 6"), true);
            return true;
        }

        HitResult hit = client.player.pick(64.0D, 0.0F, false);
        if (!(hit instanceof BlockHitResult blockHit) || blockHit.getType() == HitResult.Type.MISS) {
            client.player.displayClientMessage(Component.literal("\u00a7c[Gravity] No block selected"), true);
            return true;
        }
        SafeClientNetworking.send(new GravityPackets.SelectBlocksC2S(blockHit.getBlockPos()));
        return true;
    }

    private static boolean isCtrlDown(Minecraft client) {
        return isCtrlDown(client, 0);
    }

    private static boolean isCtrlDown(Minecraft client, int mods) {
        if ((mods & GLFW.GLFW_MOD_CONTROL) != 0) {
            return true;
        }
        long handle = client.getWindow().getWindow();
        return GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS;
    }

    private static int targetEntityId(Minecraft client) {
        HitResult hit = client.hitResult;
        if (hit instanceof EntityHitResult entityHit) {
            return entityHit.getEntity().getId();
        }
        return -1;
    }

    private static double currentTargetGravity(Minecraft client) {
        HitResult hit = client.hitResult;
        if (hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof GravityBlockEntity gravityBlock) {
            return gravityBlock.getGravityAmount();
        }
        return selectedGravity;
    }

    private static void renderHud(GuiGraphics context, net.minecraft.client.DeltaTracker tickCounter) {
        Minecraft client = Minecraft.getInstance();
        renderQuakeHint(context, client);
        if (client.player == null || client.player.getMainHandItem().getItem() != GravityItems.GRAVITY_WAND) {
            return;
        }
        if (GravityMagic.isSurfaceLogicMode(client.player)) {
            renderSurfaceHud(context, client);
            return;
        }

        String target = describeTarget(client);
        if (target == null) return;

        double force = currentTargetGravity(client);
        Entity forceTarget = currentForceTarget(client);
        Vec3 direction = currentAppliedDirection(client);
        Vec3 netForce = GravityMagic.previewComposedForce(forceTarget, direction, force);
        int centerX = context.guiWidth() / 2;
        int centerY = context.guiHeight() / 2;
        int x = centerX + 20;
        int y = centerY + 20;
        String line1 = target;
        String line2 = "F = " + GravityMagic.formatGravityMultiplier(force);
        String line3 = "Net = " + GravityMagic.formatGravityMultiplier(netForce.length());
        int width = Math.max(client.font.width(line1),
                Math.max(client.font.width(line2), client.font.width(line3))) + 10;
        int height = 46;

        context.fill(x, y, x + width, y + height, 0x66000000);
        context.drawString(client.font, Component.literal(line1), x + 5, y + 4, 0xFFFFFFFF, false);
        context.drawString(client.font, Component.literal(line2), x + 5, y + 14, 0xFF88CCFF, false);
        context.drawString(client.font, Component.literal(line3), x + 5, y + 24, 0xFFB6E37A, false);
        int barX = x + 5;
        int barY = y + 36;
        int barW = width - 10;
        int fillW = (int) Math.round(barW * Math.clamp(energy / maxEnergy, 0.0D, 1.0D));
        context.fill(barX, barY, barX + barW, barY + 5, 0xAA1A2028);
        context.fill(barX, barY, barX + fillW, barY + 5, 0xFF66CCFF);
    }

    private static void renderSurfaceHud(GuiGraphics context, Minecraft client) {
        String line = "模式 重力换向";
        Direction direction = GravityMagic.getSurfaceGravityDirection(client.player);
        String line2 = direction == null ? "右键一个方块表面" : "方向: " + direction.getSerializedName();
        int centerX = context.guiWidth() / 2;
        int centerY = context.guiHeight() / 2;
        int x = centerX + 20;
        int y = centerY + 20;
        int width = Math.max(64, Math.max(client.font.width(line), client.font.width(line2)) + 10);
        context.fill(x, y, x + width, y + 35, 0x44000000);
        context.drawString(client.font, Component.literal(line), x + 5, y + 4, 0xFFFFFFFF, false);
        context.drawString(client.font, Component.literal(line2), x + 5, y + 16, 0xFF88CCFF, false);
        int barX = x + 5;
        int barY = y + 29;
        int barW = width - 10;
        int fillW = (int) Math.round(barW * Math.clamp(energy / maxEnergy, 0.0D, 1.0D));
        context.fill(barX, barY, barX + barW, barY + 4, 0x661A2028);
        context.fill(barX, barY, barX + fillW, barY + 4, 0xAA66CCFF);
    }

    private static void showQuakeHint(String direction, int ticks) {
        quakeDirection = direction == null || direction.isBlank() ? "附近" : direction;
        quakeTicks = Math.max(1, ticks);
        quakeMaxTicks = quakeTicks;
        quakeAge = 0;
    }

    private static void tickQuakeHint() {
        if (quakeTicks <= 0) {
            return;
        }
        quakeTicks--;
        quakeAge++;
        if (quakeTicks <= 0) {
            quakeDirection = "";
            quakeMaxTicks = 0;
        }
    }

    private static void renderQuakeHint(GuiGraphics context, Minecraft client) {
        if (client.player == null || quakeTicks <= 0) {
            return;
        }
        String message = "地面传来一阵颤动，似乎在" + quakeDirection + "方向";
        int width = client.font.width(message);
        int baseX = (context.guiWidth() - width) / 2;
        int baseY = context.guiHeight() - 72;
        int shakeX = Math.round((float) Math.sin(quakeAge * 1.7D) * 2.0F);
        int shakeY = Math.round((float) Math.cos(quakeAge * 2.3D) * 1.0F);
        float fade = Math.clamp(quakeTicks / (float) Math.max(1, quakeMaxTicks), 0.0F, 1.0F);
        int alpha = Math.max(80, Math.round(255.0F * Math.min(1.0F, fade * 1.6F)));
        int color = (alpha << 24) | 0xE8D6A6;
        context.drawString(client.font, Component.literal(message), baseX + shakeX, baseY + shakeY, color, true);
    }

    private static String describeTarget(Minecraft client) {
        if (client.player != null && client.player.isShiftKeyDown()) {
            return "Self";
        }
        HitResult hit = client.hitResult;
        if (hit instanceof EntityHitResult entityHit) {
            Entity entity = entityHit.getEntity();
            return entity.getName().getString();
        }
        if (hit instanceof BlockHitResult blockHit && client.level != null) {
            BlockState state = client.level.getBlockState(blockHit.getBlockPos());
            if (!state.isAir()) {
                return state.getBlock().getName().getString();
            }
        }
        return null;
    }

    private static Entity currentForceTarget(Minecraft client) {
        if (client.player != null && client.player.isShiftKeyDown()) {
            return client.player;
        }
        HitResult hit = client.hitResult;
        if (hit instanceof EntityHitResult entityHit) {
            return entityHit.getEntity();
        }
        return null;
    }

    private static Vec3 currentAppliedDirection(Minecraft client) {
        if (client.player == null) {
            return new Vec3(0.0D, 0.0D, 1.0D);
        }
        return client.player.getViewVector(1.0F);
    }

    public static boolean isEntityInInvertedField(Entity entity) {
        return GravityMagic.isInInvertedArea(entity);
    }
}
