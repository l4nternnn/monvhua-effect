package com.kuilunfuzhe.monvhua.event;

import com.kuilunfuzhe.monvhua.features.evil_eyes.Evil_Eyes;
import com.kuilunfuzhe.monvhua.features.gravity.GravityDebugClient;
import com.kuilunfuzhe.monvhua.features.activity.UiActivityClient;
import com.kuilunfuzhe.monvhua.features.mirror.MirrorClientManager;
import com.kuilunfuzhe.monvhua.features.mirror.MirrorViewportRenderer;
import com.kuilunfuzhe.monvhua.features.paint.PaintOverlayClient;
import com.kuilunfuzhe.monvhua.features.through.ThroughClientManager;
import com.kuilunfuzhe.monvhua.features.hold_hands.HoldHandsClientState;
import com.kuilunfuzhe.monvhua.client.commandpanel.CommandPanelItemUiState;
import com.kuilunfuzhe.monvhua.client.imitate.AreaSelectClientManager;
import com.kuilunfuzhe.monvhua.gui.action.ActionEditorFragment;
import com.kuilunfuzhe.monvhua.features.bodypose.editor.BodyPoseEditorFragment;
import com.kuilunfuzhe.monvhua.gui.CombinedConfigScreen;
import com.kuilunfuzhe.monvhua.item.gazeguidance.ModItems;
import com.kuilunfuzhe.monvhua.item.mirror.mirror_of_then_and_now;
import com.kuilunfuzhe.monvhua.network.evil_eyes.EvilEyesPackets.*;
import com.kuilunfuzhe.monvhua.network.general_stage.GeneralStagePackets.*;
import com.kuilunfuzhe.monvhua.network.gazeguidance.MagicPacket;
import com.kuilunfuzhe.monvhua.network.openback.OpenOtherInventoryPayload;
import com.kuilunfuzhe.monvhua.network.openback.PlaceCarriedEntityPayload;
import com.kuilunfuzhe.monvhua.network.mirror.MirrorPackets.ChargeC2S;
import com.kuilunfuzhe.monvhua.network.SafeClientNetworking;
//import com.kuilunfuzhe.monvhua.renderer.Font_Render;
import com.kuilunfuzhe.monvhua.renderer.picturerender.AnchorButtonRenderer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import static com.kuilunfuzhe.monvhua.features.gazeguidance.GazeguidanceClient.getTargetEntity;

public class ClientTickHandler {
    private static boolean hasRequestedConfig = false;
    private static boolean lastMainHandEmpty = true;
    private static boolean lastMirrorRightClick = false;

    public static void register() {
        // Main key handling tick
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            HoldHandsClientState.tickInput(client);
            HoldHandsClientState.tickPrediction(client);
            CommandPanelItemUiState.tick(client);
            UiActivityClient.tick(client);
            ThroughClientManager.tick();
            AreaSelectClientManager.tick(client);
            ActionEditorFragment.tickActive();
            BodyPoseEditorFragment.tickWorldPlacementOverlay(client);
            if (client.player == null) return;
            if (KeyBindingHandler.commandPanelPreviousKey.consumeClick()
                    && CommandPanelItemUiState.isVisible()
                    && client.screen == null
                    && client.player.getMainHandItem().is(com.kuilunfuzhe.monvhua.item.commandpanel.CommandPanelItems.COMMAND_PANEL)) {
                if (CommandPanelItemUiState.selectPrevious()) {
                    CommandPanelItemUiState.trigger(client.player, "left_switch");
                }
            }
            if (KeyBindingHandler.commandPanelNextKey.consumeClick()
                    && CommandPanelItemUiState.isVisible()
                    && client.screen == null
                    && client.player.getMainHandItem().is(com.kuilunfuzhe.monvhua.item.commandpanel.CommandPanelItems.COMMAND_PANEL)) {
                if (CommandPanelItemUiState.selectNext()) {
                    CommandPanelItemUiState.trigger(client.player, "right_switch");
                }
            }
            if (PaintOverlayClient.isPaintEditorActive(client)) {
                return;
            }
            if (PaintOverlayClient.consumePaintEditorKeyCooldown()) {
                return;
            }
            if (KeyBindingHandler.configKey.consumeClick() && client.player.isCreative()) {
                CombinedConfigScreen.open();
            }
            if (KeyBindingHandler.bodyPoseEditorKey.consumeClick()) {
                if (GravityDebugClient.tryOpenConfig(client)) {
                    return;
                }
                if (!PaintOverlayClient.tryOpenColorScreen(client) && client.player.isCreative()) {
                    if (!BodyPoseEditorFragment.tryOpenFromTargetedEditorEntity()) {
                        BodyPoseEditorFragment.openWorldPlacementEditor();
                    }
                }
            }
            if (KeyBindingHandler.bodyPoseWorldPreviewKey.consumeClick() && client.player.isCreative()) {
                BodyPoseEditorFragment.toggleWorldPreviewModeFromKey();
            }
            if (KeyBindingHandler.actionEditorKey.consumeClick() && client.player.isCreative()) {
                ActionEditorFragment.open();
            }
            if (KeyBindingHandler.markKey.consumeClick()) {
                ItemStack mainHand = client.player.getMainHandItem();

                if (mainHand.getItem() == com.kuilunfuzhe.monvhua.item.imitate.ImitateItem.IMITATE_ITEM) {
                    AreaSelectClientManager.markPosition();
                } else if (mainHand.getItem() == Evil_Eyes.CLAIRVOYANCE_ITEM) {
                    Vec3 eye = client.player.getEyePosition();
                    Vec3 look = client.player.getViewVector(1.0f);
                    Vec3 end = eye.add(look.scale(50.0));
                    double blockDist = 50.0;
                    double entityDist = 50.0;
                    Entity entityTarget = null;
                    HitResult hit = client.player.pick(50.0, 0.0f, false);
                    if (hit.getType() == HitResult.Type.BLOCK) {
                        blockDist = hit.getLocation().distanceTo(eye);
                    }
                    for (Entity e : client.level.entitiesForRendering()) {
                        if (!(e instanceof LivingEntity) || e == client.player) continue;
                        var boxHit = e.getBoundingBox().clip(eye, end);
                        if (boxHit.isPresent()) {
                            double d = eye.distanceTo(boxHit.get());
                            if (d < entityDist) { entityDist = d; entityTarget = e; }
                        }
                    }
                    if (entityTarget != null && entityDist <= blockDist) {
                        SafeClientNetworking.send(new MarkEntityC2S(entityTarget.getId()));
                    } else if (hit.getType() == HitResult.Type.BLOCK) {
                        BlockHitResult blockHit = (BlockHitResult) hit;
                        Vec3 pos = blockHit.getLocation().add(0, 2.2, 0);
                        SafeClientNetworking.send(new PlaceParrotC2S(pos));
                        for (int i = 0; i < 30; i++)
                            client.particleEngine.createParticle(ParticleTypes.ENCHANT, pos.x, pos.y, pos.z, 0, 0.5, 0);
                    } else {
                        client.player.displayClientMessage(Component.literal("§c请对准实体或方块表面"), true);
                    }
                } else if (mainHand.getItem() == ModItems.MAGIC_STICK) {
                    Entity target = getTargetEntity(client, 50.0);
                    if (target instanceof LivingEntity) {
                        SafeClientNetworking.send(new MagicPacket(target.getId()));
                    }
                } else {
                    if (client.player.isCreative()) {
                        Entity target = getTargetEntity(client, 50.0);
                        if (target instanceof Player) {
                            SafeClientNetworking.send(new OpenOtherInventoryPayload(target.getId()));
//                            client.player.sendMessage(Text.literal("§a尝试打开目标玩家背包"), true);
                        } else {
                            client.player.displayClientMessage(Component.literal("§c请对准一名玩家"), true);
                        }
                    } else {
//                        client.player.sendMessage(Text.literal("§c查看背包功能未完善喵，仅创造模式才能使用此功能"), true);
                    }
                }
            }
        });

        // Mirror charge right-click detection
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;
            boolean rightPressed = client.options.keyUse.isDown();
            if (rightPressed != lastMirrorRightClick) {
                lastMirrorRightClick = rightPressed;
                if (client.player.getMainHandItem().getItem() == mirror_of_then_and_now.MIRROR_ITEM) {
                    SafeClientNetworking.send(new ChargeC2S(rightPressed));
                }
            }
        });

        // Request global config on first tick
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player != null && !hasRequestedConfig) {
                hasRequestedConfig = true;
                SafeClientNetworking.send(new RequestGlobalConfigC2S());
            }
        });

        // Carry entity detection (empty hand → non-empty)
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null) return;
            boolean currentEmpty = client.player.getMainHandItem().isEmpty();
            if (lastMainHandEmpty && !currentEmpty) {
                SafeClientNetworking.send(new PlaceCarriedEntityPayload());
            }
            lastMainHandEmpty = currentEmpty;
        });

        // Anchor cleanup
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level == null) {
                ThroughClientManager.setInvisible(false, 0);
                if (!AnchorButtonRenderer.anchors.isEmpty()) AnchorButtonRenderer.anchors.clear();
                MirrorClientManager.reset();
                MirrorViewportRenderer.cleanup();
                com.kuilunfuzhe.monvhua.features.evil_eyes.ClairvoyanceViewportRenderer.cleanup();
                return;
            }
            long now = System.currentTimeMillis();
            AnchorButtonRenderer.anchors.entrySet().removeIf(entry -> now - entry.getValue().lastSeenTime > 3000);
        });

        // Font_Render tick
//        ClientTickEvents.END_CLIENT_TICK.register(client -> {
//            Font_Render.tick(client);
//        });
    }
}
