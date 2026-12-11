package com.kuilunfuzhe.monvhua.item.evil_eyes;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.kuilunfuzhe.monvhua.features.evil_eyes.Evil_Eyes;
import com.kuilunfuzhe.monvhua.features.evil_eyes.server.WallEyeManager;
import com.kuilunfuzhe.monvhua.network.evil_eyes.EvilEyesPackets.OpenUIS2C;
import com.kuilunfuzhe.monvhua.network.evil_eyes.EvilEyesPackets.ViewLogicS2C;
import com.kuilunfuzhe.monvhua.network.evil_eyes.EvilEyesPackets.ViewModeS2C;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * 天眼物品，右键使用时检查玩家是否带有Silenced标签，
 * 若被沉默则发送提示消息并阻止使用，否则向客户端发送OpenUIS2C以打开天眼UI。
 */
public class ClairvoyanceItem extends Item {
    /** 用于判断玩家是否被沉默的指令标签，有此标签时无法使用天眼 */
    private static final String SILENCED_TAG = "Silenced";

    public ClairvoyanceItem(Properties settings) {
        super(settings);
    }

    /**
     * 玩家右键使用天眼物品。
     * 服务端检查Silenced标签：被沉默则提示"你难以集中精神"并返回失败，
     * 否则发送OpenUIS2C数据包打开天眼界面。
     * @return 客户端始终返回SUCCESS，服务端根据检查结果返回SUCCESS或FAIL
     */
    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (!world.isClientSide) {
            ServerPlayer player = (ServerPlayer) user;
            if (player.getTags().contains(SILENCED_TAG)) {
                player.displayClientMessage(Component.literal("§c你难以集中精神"), true);
                return InteractionResult.FAIL;
            }
            if (WallEyeManager.inMode(player)) {
                if (player.isShiftKeyDown()) {
                    com.kuilunfuzhe.monvhua.features.evil_eyes.server.WallEyeJournal.open(player, null);
                    return InteractionResult.SUCCESS;
                }
                player.displayClientMessage(Component.translatable("message.monvhua.wall_eye.controls"), true);
                return InteractionResult.SUCCESS;
            }
            if (Evil_Eyes.configManager != null) {
                int stage = Evil_Eyes.getPlayerStage(player, Evil_Eyes.configManager);
                if (!Evil_Eyes.configManager.canMark(player.getUUID(), stage)) {
                    player.displayClientMessage(Component.literal("§c今日千里眼界面打开次数已达上限"), true);
                    return InteractionResult.FAIL;
                }
                Evil_Eyes.configManager.recordMark(player.getUUID(), stage);
            }
            String mode = MonvhuaMod.getClairvoyanceViewMode(player.getUUID());
            ServerPlayNetworking.send(player, new ViewModeS2C(mode));
            ServerPlayNetworking.send(player, new ViewLogicS2C(MonvhuaMod.VIEW_LOGIC_PREFERENCE.getOrDefault(player.getUUID(), "six")));
            ServerPlayNetworking.send(player, new OpenUIS2C());
        }
        return InteractionResult.SUCCESS;
    }
}
