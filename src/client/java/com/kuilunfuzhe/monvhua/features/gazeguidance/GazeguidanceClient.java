package com.kuilunfuzhe.monvhua.features.gazeguidance;

import com.kuilunfuzhe.monvhua.event.tag_pitch;
import com.kuilunfuzhe.monvhua.network.SafeClientNetworking;
import com.kuilunfuzhe.monvhua.network.gazeguidance.MarkedListPacket;
import com.kuilunfuzhe.monvhua.network.gazeguidance.RightClickActionPacket;
import com.kuilunfuzhe.monvhua.features.possession.PossessionClient;
import com.kuilunfuzhe.monvhua.item.gazeguidance.ModItems;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * 诱导法杖客户端。
 * 管理右键长按检测（发送网络包）、能量HUD渲染、阶段提示Toast，
 * 并提供射线目标实体获取工具方法。
 */
public class GazeguidanceClient {
	private static KeyMapping stageConfigKey;
	/** 上一tick右键状态，用于上升沿检测 */
	private static boolean lastRightClickState = false;
	private static boolean lastPossessionState = false;
	/** 当前诱导法杖阶段 */
	private static int currentStrength = 0;
	/** 当前能量值 */
	private static double currentEnergy = 0;
	/** 最大能量值（100） */
	private static double maxEnergy = 100;
	/** 当前标记数量 */
	private static int currentMarkCount = 0;
	/** 最大可标记数量 */
	private static int currentMaxMarks = 0;
	private static List<MarkedName> currentMarkedNames = List.of();

	private record MarkedName(Component text, String plain) {
	}

	/**
	 * 设置能量值（由网络接收器调用）。
	 * @param current 当前能量
	 * @param max     最大能量
	 */
	public static void setEnergy(double current, double max) {
		currentEnergy = current;
		maxEnergy = max;
	}

	/**
	 * 设置标记数量（由网络接收器调用）。
	 * @param count 当前标记数
	 */
	public static void setMarkCount(int count) {
		currentMarkCount = count;
		if (count == 0) {
			currentMarkedNames = List.of();
		}
	}

	public static void setMarkedNames(List<MarkedListPacket.Entry> entries) {
		if (entries == null) {
			currentMarkedNames = List.of();
		} else {
			List<MarkedName> names = new ArrayList<>(entries.size());
			for (MarkedListPacket.Entry entry : entries) {
				names.add(new MarkedName(
						tag_pitch.coloredNameForTagOrName(entry.tag(), entry.name()),
						tag_pitch.replaceTags(entry.name())));
			}
			currentMarkedNames = names;
		}
		currentMarkCount = currentMarkedNames.size();
	}

	/**
	 * 设置诱导法杖阶段并在阶段变化时显示Toast提示。
	 * @param stage    新阶段编号
	 * @param maxMarks 最大标记数
	 */
	public static void setStrength(int stage, int maxMarks) {
		currentMaxMarks = maxMarks;
		if (stage != currentStrength) {
			currentStrength = stage;
			Minecraft client = Minecraft.getInstance();
			if (client.player != null && client.player.getMainHandItem().getItem() == ModItems.MAGIC_STICK) {
				showStageToast(stage, currentMarkCount, maxMarks);
			}
		}
	}

	private static void showStageToast(int stage, int markCount, int maxMarks) {
		Minecraft client = Minecraft.getInstance();
		SystemToast.addOrUpdate(client.getToastManager(), SystemToast.SystemToastId.NARRATOR_TOGGLE,
				Component.literal("§6诱导"),
				Component.literal("阶段 §a" + stage)
		);
	}

	/**
	 * 初始化诱导法杖客户端。
	 * 注册tick事件处理（右键长按检测）和HUD能量条渲染。
	 * 网络包接收器已移至ClairvoyanceClient统一管理。
	 */
	public static void initialize() {
		// 所有接收器已移至 ClairvoyanceClient，此处不再注册
		// 只保留业务逻辑所需的初始化（如按键绑定）
//		stageConfigKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
//				"key.gazeguidance.stage_config", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_U, "category.gazeguidance"));

		// Tick 事件处理（右键长按检测）
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (client.player == null) return;
			// 右键长按检测
			boolean rightPressed = client.options.keyUse.isDown();
			boolean possessing = PossessionClient.isActive();
			if (possessing != lastPossessionState) {
				lastPossessionState = possessing;
				lastRightClickState = rightPressed;
			}
			if (rightPressed != lastRightClickState) {
				lastRightClickState = rightPressed;
				ItemStack stack = client.player.getMainHandItem();
				if (stack.getItem() == ModItems.MAGIC_STICK) {
					SafeClientNetworking.send(new RightClickActionPacket(rightPressed));
				}
			}
			// K 键打开配置界面（仅创造模式）
//			if (stageConfigKey.wasPressed() && client.player.isCreative()) {
//				// 注意：StageConfigScreen 可能需要从旧包导入，但此处暂时注释
//				// client.setScreen(new StageConfigScreen(null));
//				client.player.sendMessage(Text.literal("§a阶段配置界面待实现"), true);
//			} else if (stageConfigKey.wasPressed()) {
//				client.player.sendMessage(Text.literal("§c仅创造模式可配置"), true);
//			}
		});

		// HUD 渲染（能量条）
		net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback.EVENT.register((drawContext, tickDelta) -> {
			Minecraft client = Minecraft.getInstance();
			if (client.player == null) return;
			ItemStack mainHand = client.player.getMainHandItem();
			if (mainHand.getItem() != ModItems.MAGIC_STICK) return;

			int screenWidth = drawContext.guiWidth();
			int screenHeight = drawContext.guiHeight();
			int barWidth = 80;  // 能量条宽度
			int barHeight = 5;  // 能量条高度
			int x = (screenWidth - barWidth) / 2; // 屏幕水平居中
			int y = screenHeight - 49; // 能量条Y坐标，紧贴经验条上方

			drawContext.fill(x, y, x + barWidth, y + barHeight, 0xFF444444); // 能量条背景（深灰）
			int fillWidth = (int)(barWidth * (currentEnergy / maxEnergy));
			drawContext.fill(x, y, x + fillWidth, y + barHeight, 0xFF55AAFF); // 能量条前景（蓝色）

			String text = String.format("%.1f/%.0f", currentEnergy, maxEnergy);
			int textX = x + barWidth + 5; // 文字在能量条右侧5像素
			int textY = y - 2; // 文字在能量条上方2像素
			drawContext.drawString(client.font, text, textX, textY, 0xFF5555, true);
			renderMarkedList(drawContext, client);
		});

//		System.out.println("GazeguidanceClient: Initialized (receivers moved to ClairvoyanceClient)")
//		;
	}

	private static void renderMarkedList(net.minecraft.client.gui.GuiGraphics drawContext, Minecraft client) {
		int x = 10;
		int y = Math.max(36, drawContext.guiHeight() / 2 - 58);
		int width = 140;
		int rowHeight = 11;
		int visibleRows = Math.max(1, Math.min(currentMarkedNames.size(), 8));
		int rows = currentMarkedNames.isEmpty() ? 1 : visibleRows;
		int height = 22 + rows * rowHeight + 5;

		drawContext.fill(x, y, x + width, y + height, 0x8809121D);
		drawContext.fill(x, y, x + width, y + 1, 0xFF66BFFF);
		drawContext.fill(x, y + height - 1, x + width, y + height, 0xFF66BFFF);
		drawContext.fill(x, y, x + 1, y + height, 0xFF66BFFF);
		drawContext.fill(x + width - 1, y, x + width, y + height, 0xFF66BFFF);

		String title = "诱导标记 " + currentMarkCount + "/" + currentMaxMarks;
		drawContext.drawString(client.font, title, x + 6, y + 6, 0xFFFFFF, true);
		if (currentMarkedNames.isEmpty()) {
			drawContext.drawString(client.font, "无标记", x + 8, y + 20, 0xFFAAAAAA, true);
			return;
		}
		for (int i = 0; i < visibleRows; i++) {
			MarkedName name = currentMarkedNames.get(i);
			String prefix = (i + 1) + ". ";
			int rowY = y + 20 + i * rowHeight;
			drawContext.drawString(client.font, prefix, x + 8, rowY, 0xFFEAF6FF, true);
			int nameX = x + 8 + client.font.width(prefix);
			Component nameText = name.text();
			if (client.font.width(nameText) > width - 26) {
				nameText = Component.literal(client.font.plainSubstrByWidth(name.plain(), width - 34) + "...").withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE);
			}
			drawContext.drawString(client.font, nameText, nameX, rowY, 0xFFEAF6FF, true);
		}
	}

		/**
		 * 射线检测获取玩家视线方向最近的活体实体。
		 * 在maxRange范围内沿玩家视线做包围盒射线检测，返回最近的命中实体。
		 *
		 * @param client   Minecraft客户端实例
		 * @param maxRange 最大检测距离
		 * @return 最近的活体实体，未命中则返回null
		 */
		public static Entity getTargetEntity(Minecraft client, double maxRange) {
		if (client.player == null || client.level == null) return null;
		Vec3 start = client.player.getEyePosition();
		Vec3 direction = client.player.getViewVector(1.0f);
		Vec3 end = start.add(direction.scale(maxRange));
		AABB searchBox = client.player.getBoundingBox().expandTowards(direction.scale(maxRange)).inflate(1.0);
		Entity closest = null;
		double closestDistSq = maxRange * maxRange;
		for (Entity entity : client.level.getEntities(client.player, searchBox,
				e -> e instanceof LivingEntity && e.isAlive())) {
			Vec3 hitPos = entity.getBoundingBox().clip(start, end).orElse(null);
			if (hitPos != null) {
				double distSq = start.distanceToSqr(hitPos);
				if (distSq < closestDistSq) {
					closestDistSq = distSq;
					closest = entity;
				}
			}
		}
		return closest;
	}
}
