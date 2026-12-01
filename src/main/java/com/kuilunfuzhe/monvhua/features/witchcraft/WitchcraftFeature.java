package com.kuilunfuzhe.monvhua.features.witchcraft;

import com.kuilunfuzhe.monvhua.features.imitate.ImitateManager;
import com.kuilunfuzhe.monvhua.network.imitate.ResetCooldownsS2CPacket;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import static com.kuilunfuzhe.monvhua.MonvhuaMod.LOGGER;
import static com.kuilunfuzhe.monvhua.MonvhuaMod.MOD_ID;

/** Owns the stage displayed for each player and its transition messages. */
public final class WitchcraftFeature {
    public static final String OBJECTIVE_NAME = "monvhua";
    // ===== 魔女化效果系统 =====
    private static final EnumMap<WitchRole, EnumMap<WitchStage, Holder<MobEffect>>> EFFECTS =
            new EnumMap<>(WitchRole.class);
    private static final Map<UUID, Holder<MobEffect>> lastEffect = new HashMap<>();

    // 腐化阶段随机调度
    private static final Random RANDOM = new Random();
    private static final Map<UUID, List<String>> pendingTainted = new HashMap<>();
    private static final Map<UUID, Integer> pendingTaintedDelay = new HashMap<>();

    private int tickCounter;

    public static void registerEffects() {
        // ===== 1. 注册 112 个 DisplayOnlyEffect 实例 =====
        int count = 0;
        for (WitchRole role : WitchRole.values()) {
            EnumMap<WitchStage, Holder<MobEffect>> roleMap = new EnumMap<>(WitchStage.class);
            for (WitchStage stage : WitchStage.values()) {
                String effectId = role.id + "_" + stage.id;
                Holder<MobEffect> holder = Registry.registerForHolder(
                        BuiltInRegistries.MOB_EFFECT,
                        ResourceLocation.fromNamespaceAndPath(MOD_ID, effectId),
                        new DisplayOnlyEffect(stage.category, stage.color)
                );
                roleMap.put(stage, holder);
                count++;
            }
            EFFECTS.put(role, roleMap);
        }
        LOGGER.info("[{}] Registered {} role x stage effects.", MOD_ID, count);
    }

    public void tick(MinecraftServer server) {
        tickCounter++;
        if (tickCounter < 20) return;
        tickCounter = 0;

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            UUID uuid = player.getUUID();
            WitchRole role = WitchRole.fromPlayer(player);

            // 先处理待发送的腐化消息
            processPendingTainted(player, uuid);

            if (role == null) {
                Holder<MobEffect> prev = lastEffect.remove(uuid);
                if (prev != null) player.removeEffect(prev);
                cancelPendingTainted(uuid);
                continue;
            }

            Scoreboard scoreboard = player.getScoreboard();
            Objective objective = scoreboard.getObjective(OBJECTIVE_NAME);
            if (objective == null) continue;

            var info = scoreboard.getPlayerScoreInfo(player, objective);
            int value = info == null ? 0 : info.value();
            WitchStage stage = WitchStage.fromScore(value);
            if (stage == WitchStage.PROTO_WITCH
                    && player.getTags().contains("MonvhuaFull")) {
                stage = WitchStage.WITCH;
            }
            Holder<MobEffect> desired = EFFECTS.get(role).get(stage);

            Holder<MobEffect> previous = lastEffect.get(uuid);
            if (previous == desired) continue;

            // 阶段/角色变化：取消所有待发送的腐化消息
            cancelPendingTainted(uuid);
            lastEffect.put(uuid, desired);
            if (previous != null) player.removeEffect(previous);
            player.addEffect(new MobEffectInstance(
                    desired,
                    -1, // 无限持续时间
                    0, false, false, true
            ));

            // 聊天消息
            String fullName = "魔女化阶段——" + stage.displayName;
            if (previous != null) {
                player.sendSystemMessage(
                        Component.literal("【阶段变化】").withStyle(ChatFormatting.GRAY)
                                .append(Component.literal(fullName).withStyle(stage.chatColor))
                );
                ImitateManager.resetCooldowns(uuid);
                ServerPlayNetworking.send(player, new ResetCooldownsS2CPacket());
            }
            player.sendSystemMessage(
                    Component.literal("◆ " + fullName).withStyle(stage.chatColor, ChatFormatting.BOLD)
            );

            // 阶段描述
            if (stage == WitchStage.TAINTED) {
                List<String> variants = new ArrayList<>(role.taintedVariants);
                Collections.shuffle(variants, RANDOM);
                String description = variants.get(0);
                player.sendSystemMessage(
                        Component.literal(description).withStyle(ChatFormatting.GRAY)
                );
                if (variants.size() >= 3) {
                    pendingTainted.put(uuid, new ArrayList<>(variants.subList(1, 3)));
                    pendingTaintedDelay.put(uuid, 90 + RANDOM.nextInt(61));
                }
            } else {
                String description = role.getDialogue(stage);
                ChatFormatting descColor = stage.threshold >= 60 ? ChatFormatting.DARK_RED : ChatFormatting.GRAY;
                player.sendSystemMessage(
                        Component.literal(description).withStyle(descColor)
                );
            }
        }
    }

    public static void forgetPlayer(UUID uuid) {
        lastEffect.remove(uuid);
        cancelPendingTainted(uuid);
    }

    private static void processPendingTainted(ServerPlayer player, UUID uuid) {
        Integer delay = pendingTaintedDelay.get(uuid);
        if (delay == null) return;

        if (delay > 0) {
            pendingTaintedDelay.put(uuid, delay - 1);
            return;
        }

        List<String> queue = pendingTainted.get(uuid);
        if (queue != null && !queue.isEmpty()) {
            String msg = queue.remove(0);
            player.sendSystemMessage(
                    Component.literal(msg).withStyle(ChatFormatting.GRAY)
            );
        }

        if (queue == null || queue.isEmpty()) {
            cancelPendingTainted(uuid);
        } else {
            pendingTaintedDelay.put(uuid, 90 + RANDOM.nextInt(61));
        }
    }

    private static void cancelPendingTainted(UUID uuid) {
        pendingTainted.remove(uuid);
        pendingTaintedDelay.remove(uuid);
    }
}
