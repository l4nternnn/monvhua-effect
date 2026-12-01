package com.kuilunfuzhe.monvhua.item.mirror;

import com.kuilunfuzhe.monvhua.command.mirror.MirrorCommand;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/**
 * 古今镜物品，右键使用时检查Silenced标签，
 * 若当前视口已激活则点击关闭视口；视口未激活时不做操作（充能由长按机制处理）。
 */
public class MirrorOfThenAndNowItem extends Item {
	/** 沉默标签，有此标签的玩家无法使用古今镜 */
	private static final String SILENCED_TAG = "Silenced";

	public MirrorOfThenAndNowItem(Properties settings) {
		super(settings);
	}

	/**
	 * 玩家右键使用古今镜。
	 * 服务端检查Silenced标签，被沉默则提示失败；
	 * 若视口已激活则切换关闭视口（视口未激活时由hold-to-charge机制处理充能，此处不做操作）。
	 * @return 客户端始终返回SUCCESS，服务端根据检查返回SUCCESS或FAIL
	 */
	@Override
	public InteractionResult use(Level world, Player user, InteractionHand hand) {
		if (!world.isClientSide && user instanceof ServerPlayer serverPlayer) {
			if (serverPlayer.getTags().contains(SILENCED_TAG)) {
				serverPlayer.displayClientMessage(Component.literal("§c你难以集中精神"), true);
				return InteractionResult.FAIL;
			}
			UUID uuid = serverPlayer.getUUID();
			// 如果视口已激活，右键关闭视口
			if (MirrorCommand.VIEWPORT_ACTIVE.getOrDefault(uuid, false)) {
				MirrorCommand.toggleViewport(serverPlayer);
			}
			// 视口未激活时不做操作 —— 充能由长按机制处理
		}
		return InteractionResult.SUCCESS;
	}
}
