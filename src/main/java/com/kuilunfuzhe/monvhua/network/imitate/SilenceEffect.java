package com.kuilunfuzhe.monvhua.network.imitate;

import com.kuilunfuzhe.monvhua.features.imitate.ImitateManager;
import com.kuilunfuzhe.monvhua.item.config.ImitateConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

public class SilenceEffect {

    private static final Logger LOGGER = LoggerFactory.getLogger("Monvhua/Silence");

    public static void execute(ServerPlayer caster, UUID targetUUID) {
        if (!ImitateManager.canUseSilence(caster)) {
            int remaining = ImitateManager.getSilenceCooldownRemaining(caster);
            caster.displayClientMessage(Component.literal("§c静音冷却中，请等待").append(Component.literal(String.valueOf(remaining)).withStyle(ChatFormatting.RED)).append(Component.literal("秒")), true);
            LOGGER.info("静音冷却中，剩余{}秒", remaining);
            return;
        }

        int stage = ImitateManager.getPlayerStage(caster);
        ImitateConfig config = ImitateConfig.getInstance();
        double radius = config.getSilenceRadius(stage);
        int duration = config.getSilenceDuration(stage);

        ServerLevel world = (ServerLevel) caster.level();
        Vec3 casterPos = caster.position();

        LOGGER.info("=== 静音效果触发 ===");
        LOGGER.info("释放者: {}", caster.getName().getString());
        LOGGER.info("目标UUID: {}", targetUUID);
        LOGGER.info("检测半径: {}", radius);
        LOGGER.info("持续时间: {}秒", duration);

        ServerPlayer target = world.getServer().getPlayerList().getPlayer(targetUUID);
        if (target == null) {
            caster.displayClientMessage(Component.literal("§c目标玩家不存在"), true);
            LOGGER.info("目标玩家不存在");
            return;
        }

        double distance = casterPos.distanceTo(target.position());
        if (distance > radius) {
            caster.displayClientMessage(Component.literal("§c目标玩家超出范围"), true);
            LOGGER.info("目标玩家超出范围，距离: {}", distance);
            return;
        }

        if (target.equals(caster)) {
            caster.displayClientMessage(Component.literal("§c不能对自己使用静音"), true);
            LOGGER.info("不能对自己使用静音");
            return;
        }

        caster.displayClientMessage(Component.literal("§a魔法正在进行静音").withStyle(ChatFormatting.GREEN), true);

        target.displayClientMessage(Component.literal("§c似乎突然什么也听不见了..."), false);

        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 400, 0, false, false, true));
        target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 140, 0, false, false, true));

        SilenceServerManager.startSilence(target.getUUID(), caster.getUUID(), duration);

        SilenceEffectS2CPacket effectPacket = new SilenceEffectS2CPacket(target.getUUID(), duration);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(target, effectPacket);

        ImitateManager.startSilenceCooldown(caster);
        LOGGER.info("静音效果已应用，冷却已开始");
    }
}