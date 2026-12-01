package com.kuilunfuzhe.monvhua.features.evil_eyes;

import com.kuilunfuzhe.monvhua.event.tag_pitch;
import com.kuilunfuzhe.monvhua.features.evil_eyes.server.CameraWatchManager;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import java.util.UUID;

/**
 * 观看模式操作拦截器 —— 阻断观看模式下的玩家攻击/破坏/交互/使用操作。
 * <p>
 * 同时提供"邪恶印记"(signed_evil)功能：玩家可以在潜行副手持千里眼时右键实体/方块，
 * 给主手物品打上签名的NBT标签。携带签名物品的玩家将被自动标记。
 */
public class ViewingModeBlocker {

	/** 已通知的 signed_evil 标记者-被标记者对集合（会话级别，永不过期），用于避免重复提示 */
	private static final java.util.Set<String> SIGNED_EVIL_NOTIFIED = java.util.concurrent.ConcurrentHashMap.newKeySet();

	/**
	 * 注册所有事件拦截器。
	 * <ol>
	 *   <li>阻止实体攻击 —— 潜行+副手千里眼→签名物品；观看模式→拒绝攻击</li>
	 *   <li>阻止破坏方块 —— 同上逻辑</li>
	 *   <li>物品栏扫描：检测携带signed_evil物品的玩家并自动标记</li>
	 *   <li>阻止使用方块/实体交互/使用物品 —— 观看模式下全部拒绝</li>
	 * </ol>
	 */
	public static void register() {



		// 阻止实体攻击
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
			if (player instanceof ServerPlayer serverPlayer) {
				if (serverPlayer.isShiftKeyDown() && serverPlayer.getOffhandItem().getItem() == Evil_Eyes.CLAIRVOYANCE_ITEM && !serverPlayer.getMainHandItem().isEmpty()) {
					ItemStack mainHand = serverPlayer.getMainHandItem();
					CustomData existing = mainHand.get(DataComponents.CUSTOM_DATA);
					CompoundTag nbt = existing != null ? existing.copyTag() : new CompoundTag();
					if (!nbt.contains(Evil_Eyes.SIGNED_EVIL_KEY)) {
						nbt.putString(Evil_Eyes.SIGNED_EVIL_KEY, serverPlayer.getUUID().toString());
						nbt.putString(Evil_Eyes.SIGNED_EVIL_ID_KEY, UUID.randomUUID().toString());
						mainHand.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));
						serverPlayer.displayClientMessage(Component.literal("§8这个物品似乎哪里怪怪的"), true);
					} else {
						serverPlayer.displayClientMessage(Component.literal("§c该物品已被标记"), true);
					}
					return InteractionResult.SUCCESS;
				}
				if (isViewing(serverPlayer)) {
					serverPlayer.displayClientMessage(Component.literal("§c观看模式下无法攻击"), true);
					return InteractionResult.FAIL;
				}
			}
			return InteractionResult.PASS;
		});

		// 阻止破坏方块（左键）
		AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
			if (player instanceof ServerPlayer serverPlayer) {
				if (serverPlayer.isShiftKeyDown() && serverPlayer.getOffhandItem().getItem() == Evil_Eyes.CLAIRVOYANCE_ITEM && !serverPlayer.getMainHandItem().isEmpty()) {
					ItemStack mainHand = serverPlayer.getMainHandItem();
					CustomData existing = mainHand.get(DataComponents.CUSTOM_DATA);
					CompoundTag nbt = existing != null ? existing.copyTag() : new CompoundTag();
					if (!nbt.contains(Evil_Eyes.SIGNED_EVIL_KEY)) {
						nbt.putString(Evil_Eyes.SIGNED_EVIL_KEY, serverPlayer.getUUID().toString());
						nbt.putString(Evil_Eyes.SIGNED_EVIL_ID_KEY, UUID.randomUUID().toString());
						mainHand.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));
						serverPlayer.displayClientMessage(Component.literal("§a物品已标记§c洞察印记§a"), true);
					} else {
						serverPlayer.displayClientMessage(Component.literal("§c该物品已被标记"), true);
					}
					return InteractionResult.SUCCESS;
				}
				if (isViewing(serverPlayer)) {
					serverPlayer.displayClientMessage(Component.literal("§c观看模式下无法破坏方块"), true);
					return InteractionResult.FAIL;
				}
			}
			return InteractionResult.PASS;
		});


		// Scan player inventories for signed_evil items and auto-mark holders
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			long now = server.getLevel(Level.OVERWORLD).getGameTime();
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
					ItemStack stack = player.getInventory().getItem(i);
					if (stack.isEmpty()) continue;
					CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
					if (customData == null) continue;
					CompoundTag nbt = customData.copyTag();
					if (!nbt.contains(Evil_Eyes.SIGNED_EVIL_KEY)) continue;
					String uuidStr = nbt.getString(Evil_Eyes.SIGNED_EVIL_KEY).orElse(null);
					if (uuidStr == null) continue;
					UUID markerUuid;
					try {
						markerUuid = UUID.fromString(uuidStr);
					} catch (IllegalArgumentException e) {
						continue;
					}
					Evil_Eyes.ensureSignedItemId(stack);
					if (markerUuid.equals(player.getUUID())) continue;
					if (!Evil_Eyes.canMarkTarget(player)) continue;
					if (Evil_Eyes.isUnmarkCoolingDownFor(markerUuid, player.getUUID(), now)) continue;
					String pairKey = markerUuid.toString() + ":" + player.getUUID().toString();
					boolean firstTime = SIGNED_EVIL_NOTIFIED.add(pairKey);
					if (!Evil_Eyes.hasActiveMark(markerUuid, player.getUUID())) {
						Evil_Eyes.addMark(markerUuid, player.getUUID(), now + 36000);
						ServerPlayer markerPlayer = server.getPlayerList().getPlayer(markerUuid);
						if (markerPlayer != null) {
							Evil_Eyes.syncMarkedListToClient(markerPlayer);
						}
						if (firstTime) {
							Component markerChatMessage = Component.literal("\u00A7c[\u6D1E\u5BDF\u5370\u8BB0] " + tag_pitch.entityDisplayName(player) + " \u643A\u5E26\u4E86\u4F60\u7684\u6807\u8BB0\u7269\u54C1");
							Component holderChatMessage = Component.literal("\u00A7c\u8FD9\u4E2A\u7269\u54C1\u611F\u89C9\u54EA\u91CC\u602A\u602A\u7684");
							if (markerPlayer != null) {
								markerPlayer.displayClientMessage(markerChatMessage, false);
							}
							player.displayClientMessage(holderChatMessage, false);
							if (markerPlayer != null) {
								markerPlayer.displayClientMessage(Component.literal("§c[洞察印记] " + tag_pitch.entityDisplayName(player) + " 携带了你的标记物品"), true);
							}
							player.displayClientMessage(Component.literal("§c这个物品感觉哪里怪怪的"), true);
						}
					}
					break;
				}
			}
		});

		// 阻止使用方块（右键）
		UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
			if (player instanceof ServerPlayer serverPlayer && isViewing(serverPlayer)) {
				serverPlayer.displayClientMessage(Component.literal("§c观看模式下无法使用方块"), true);
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});

		// 阻止实体交互（右键实体）
		UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
			if (player instanceof ServerPlayer serverPlayer && isViewing(serverPlayer)) {
				serverPlayer.displayClientMessage(Component.literal("§c观看模式下无法与实体交互"), true);
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});

		// 阻止使用物品（右键空气）
		UseItemCallback.EVENT.register((player, world, hand) -> {
			if (player instanceof ServerPlayer serverPlayer && isViewing(serverPlayer)) {
				serverPlayer.displayClientMessage(Component.literal("§c观看模式下无法使用物品"), true);
				return InteractionResult.FAIL;
			}
			return InteractionResult.PASS;
		});
	}

	/**
	 * 判断玩家是否处于观看模式（综合检查 Evil_Eyes 和 CameraWatchManager 两处状态）。
	 *
	 * @param player 目标玩家
	 * @return 是否正在观看某个实体
	 */
	public static boolean isViewing(ServerPlayer player) {
		if (Evil_Eyes.isWatching(player)) return true;
		if (CameraWatchManager.isWatching(player)) return true;
		return false;
	}
}
