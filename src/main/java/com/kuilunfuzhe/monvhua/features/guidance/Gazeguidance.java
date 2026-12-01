package com.kuilunfuzhe.monvhua.features.guidance;

import com.kuilunfuzhe.monvhua.event.tag_pitch;
import com.kuilunfuzhe.monvhua.features.possession.PossessionManager;
import com.kuilunfuzhe.monvhua.item.gazeguidance.ModItems;
import com.kuilunfuzhe.monvhua.item.config.GazeConfig;
import com.kuilunfuzhe.monvhua.network.gazeguidance.*;
//import com.shushuwonie.client.network.gazeguidance.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Scoreboard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class Gazeguidance {
	public static final String MOD_ID = "gazeguidance";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static final long COOLDOWN_TICKS = 100;
	private static final Map<UUID, Long> lastFocusEndTime = new ConcurrentHashMap<>();

	private static final Map<UUID, Double> playerEnergy = new ConcurrentHashMap<>();
	private static final Map<UUID, Map<UUID, Long>> playerMarkedEntities = new ConcurrentHashMap<>();
	private static final Map<UUID, UUID> markedEntityOwners = new ConcurrentHashMap<>();
	private static final Map<UUID, FocusState> playerFocusStates = new ConcurrentHashMap<>();

	private static final Map<UUID, Integer> lastSentStage = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> focusStartTime = new ConcurrentHashMap<>();

	private static int globalEnergySyncTick = 0;
	private static int particleTickCounter = 0;

	// 焦点类型枚举
	private enum FocusType { SELF, ENTITY, STATIC }
	private record FocusState(UUID focusEntityId, FocusType focusType) {}

	private static final Set<String> SPECIAL_NAMES = Set.of("shushuwonie", "Remio","Ice_in_North");

	// 禁用状态（内存存储，服务器重启后重置）
	private static final Set<UUID> IMAGES_DISABLED = ConcurrentHashMap.newKeySet();
	private static final Set<UUID> PARTICLES_DISABLED = ConcurrentHashMap.newKeySet();


	// ========== 阶段计算 ==========
	private static int getStageFromScore(int score) {
		if (score <= 5) return 1;
		else if (score <= 20) return 2;
		else if (score <= 40) return 3;
		else if (score <= 60) return 4;
		else if (score <= 70) return 5;
		else if (score <= 80) return 6;
		else return 7;
	}

	private static int getPlayerStage(Player player) {
		Scoreboard scoreboard = player.level().getScoreboard();
		var objective = scoreboard.getObjective("monvhua");
		if (objective == null) return 1;
		var score = scoreboard.getPlayerScoreInfo(player, objective);
		if (score == null) return 1;
		int rawScore = Math.max(0, Math.min(100, score.value()));
		return getStageFromScore(rawScore);
	}

	// ========== 阶段属性 ==========
	private static double getAttractRadiusFromStage(int stage) {
		return GazeConfig.getInstance().getRadius(stage);
	}

	private static int getMaxMarkedCount(int stage) {
		return GazeConfig.getInstance().getMaxMarks(stage);
	}

	private static void sendStageIfChanged(ServerPlayer player, int newStage) {
		UUID uuid = player.getUUID();
		Integer last = lastSentStage.get(uuid);
		if (last == null || last != newStage) {
			lastSentStage.put(uuid, newStage);
			double drain = GazeConfig.getInstance().getEnergyDrain(newStage);
			double regen = GazeConfig.getInstance().getEnergyRegen(newStage);
			double range = GazeConfig.getInstance().getRadius(newStage);
			int maxMarks = GazeConfig.getInstance().getMaxMarks(newStage);
			ServerPlayNetworking.send(player, new StrengthPacket(newStage, drain, regen, range, maxMarks));
//			LOGGER.info("发送阶段 {} 消耗={} 回复={} 范围={} 最大标记={}", newStage, drain, regen, range, maxMarks);
		}
	}


	public static void initialize() {


		// 命令
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				dispatcher.register(Commands.literal("clairvoyance_千里眼")
						.then(Commands.literal("resetcooldown_重置冷却")
								.executes(context -> {
									Player player = context.getSource().getPlayer();
									if (player != null) {
										lastFocusEndTime.remove(player.getUUID());
										context.getSource().sendSuccess(() -> Component.literal("§a已重置你的诱导冷却"), false);
									}
									return 1;
								})
								.then(Commands.argument("target", EntityArgument.player())
										.requires(source -> source.hasPermission(2))
										.executes(context -> {
											Player target = EntityArgument.getPlayer(context, "target");
											lastFocusEndTime.remove(target.getUUID());
											context.getSource().sendSuccess(() -> Component.literal("§a已重置 " + tag_pitch.entityDisplayName(target) + " 的诱导冷却"), false);
											return 1;
										})
								)

						)
						.then(Commands.literal("clearmarks_清除诱导标记实体")
								.requires(source -> source.hasPermission(2))  // 需要 OP 权限（2级）或创造模式可自行调整
								.executes(context -> {
									playerMarkedEntities.clear();
									markedEntityOwners.clear();
									// 广播标记数量清零给所有在线玩家
									for (ServerPlayer player : context.getSource().getServer().getPlayerList().getPlayers()) {
										syncMarkedState(player);
									}
									context.getSource().sendSuccess(() -> Component.literal("§a已清除所有标记实体"), false);
									return 1;
								})
						)

						// 在 CommandRegistrationCallback 内部添加以下两个 then
						.then(Commands.literal("toggleimages_开关图片")
								.requires(source -> source.hasPermission(2))
								.then(Commands.argument("target", EntityArgument.player())
										.executes(context -> {
											ServerPlayer target = EntityArgument.getPlayer(context, "target");
											UUID uuid = target.getUUID();
											// 当前是否被禁用？如果禁用，则要开启；否则要关闭。
											boolean currentlyDisabled = IMAGES_DISABLED.contains(uuid);
											boolean newState = currentlyDisabled;  // 新状态：true=开启，false=关闭
											if (currentlyDisabled) {
												IMAGES_DISABLED.remove(uuid);
											} else {
												IMAGES_DISABLED.add(uuid);
											}
											ServerPlayNetworking.send(target, new ToggleImagesS2CPacket(newState));
											context.getSource().sendSuccess(() ->
													Component.literal("§a已" + (newState ? "开启" : "关闭") + "玩家 " + tag_pitch.entityDisplayName(target) + " 的图片显示"), false);
											return 1;
										})
								)
						)
						.then(Commands.literal("toggleparticles_开关粒子")
								.requires(source -> source.hasPermission(2))
								.then(Commands.argument("target", EntityArgument.player())
										.executes(context -> {
											ServerPlayer target = EntityArgument.getPlayer(context, "target");
											UUID uuid = target.getUUID();
											boolean currentlyDisabled = PARTICLES_DISABLED.contains(uuid);
											boolean newState = currentlyDisabled;  // 新状态：true=开启，false=关闭
											if (currentlyDisabled) {
												PARTICLES_DISABLED.remove(uuid);
											} else {
												PARTICLES_DISABLED.add(uuid);
											}
											// 粒子环不需要客户端包，服务端直接判断集合即可
											context.getSource().sendSuccess(() ->
													Component.literal("§a已" + (newState ? "开启" : "关闭") + "玩家 " + tag_pitch.entityDisplayName(target) + " 的粒子环显示"), false);
											return 1;
										})
								)
						)
				)
		);

		// 注册网络包


		// 禁止左键破坏方块
		AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
			ItemStack stack = player.getItemInHand(hand);
			return stack.getItem() == ModItems.MAGIC_STICK ? InteractionResult.FAIL : InteractionResult.PASS;
		});

		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> cleanupPlayerState(handler.player));

		// 右键长按开始/结束诱导
		ServerPlayNetworking.registerGlobalReceiver(RightClickActionPacket.ID, (payload, context) -> {
			context.server().execute(() -> {
				Player player = context.player();
                    if (player.getTags().contains("Silenced")) { player.displayClientMessage(net.minecraft.network.chat.Component.literal("§c你难以集中精神"), true); return; }
				if (player.getMainHandItem().getItem() != ModItems.MAGIC_STICK) return;
				if (payload.start()) {
					setTemporaryFocus(player, player.level(), player.isShiftKeyDown());
				} else {
					endFocus(player);
				}
				if (player instanceof ServerPlayer serverPlayer) {
					PossessionManager.refreshControllerView(serverPlayer);
				}
			});
		});
		// 客户端请求配置
		ServerPlayNetworking.registerGlobalReceiver(RequestConfigC2SPacket.ID, (payload, context) -> {
			ServerPlayer player = context.player();
			String json = GazeConfig.getInstance().toJson(); // 需要 GazeConfig 有 toJson()
			ServerPlayNetworking.send(player, new SyncConfigS2CPacket(json));
		});

// 客户端更新配置
		ServerPlayNetworking.registerGlobalReceiver(UpdateConfigC2SPacket.ID, (payload, context) -> {
			context.server().execute(() -> {
				GazeConfig newConfig = GazeConfig.fromJson(payload.json());
				GazeConfig.setInstance(newConfig);
				// 广播新配置给所有在线玩家（无论模式）
				for (ServerPlayer player : context.server().getPlayerList().getPlayers()) {
					ServerPlayNetworking.send(player, new SyncConfigS2CPacket(newConfig.toJson()));
				}
				// 仅当发起更新的玩家是创造模式时，显示成功提示（通常已经是创造模式，但二次确认）
				if (context.player() != null && context.player().isCreative()) {
					context.player().displayClientMessage(Component.literal("§a配置已更新并同步至所有玩家"), false);
				}
			});
		});
		// G 键标记实体（支持取消）
		ServerPlayNetworking.registerGlobalReceiver(MagicPacket.ID, (payload, context) -> {
			context.server().execute(() -> {
				var player = context.player();
				var world = player.level();
                    if (player.getTags().contains("Silenced")) { player.displayClientMessage(net.minecraft.network.chat.Component.literal("§c你难以集中精神"), true); return; }
				var entity = world.getEntity(payload.entityId());
				if (entity instanceof LivingEntity target && player.getMainHandItem().getItem() == ModItems.MAGIC_STICK) {
					double maxRange = 30.0;
					if (player.distanceToSqr(target) > maxRange * maxRange) {
						player.displayClientMessage(Component.literal("§c目标过远，无法标记"), true);
						return;
					}

					UUID targetUuid = target.getUUID();
					int stage = getPlayerStage(player);
					int maxMarks = getMaxMarkedCount(stage);

					Map<UUID, Long> marks = getMarks(player.getUUID());
					if (marks.containsKey(targetUuid)) {
						// 取消标记
						removeMark(player.getUUID(), targetUuid);
						player.displayClientMessage(Component.literal("§e已取消标记 " + tag_pitch.entityDisplayName(target)), true);
						if (player instanceof ServerPlayer sp) {
							sendStageIfChanged(sp, stage);
							syncMarkedState(sp);
						}
					} else {
						UUID owner = markedEntityOwners.get(targetUuid);
						if (owner != null && !owner.equals(player.getUUID())) {
							player.displayClientMessage(Component.literal("§c该实体已被其他玩家标记"), true);
							return;
						}
						if (marks.size() >= maxMarks) {
							player.displayClientMessage(Component.literal("§c标记已达上限，无法继续标记"), true);
							return;
						}
						long expiryTime = world.getGameTime() + 1200;
						addMark(player.getUUID(), targetUuid, expiryTime);
						player.displayClientMessage(Component.literal("§a已标记 " + tag_pitch.entityDisplayName(target) + " (持续60秒)"), true);
						if (player instanceof ServerPlayer sp) {
							sendStageIfChanged(sp, stage);
							syncMarkedState(sp);
						}
//						LOGGER.info("标记 {} (阶段 {})", target.getName().getString(), stage);
					}
				}
			});
		});

		// 每 tick 处理
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				FocusState state = playerFocusStates.get(player.getUUID());
				if (state == null) continue;

				int newStage = getPlayerStage(player);
				sendStageIfChanged(player, newStage);

				Entity focus = findEntity(server, state.focusEntityId());
				if (focus == null || !focus.isAlive()) {
					endFocus(player);
					continue;
				}

				boolean valid = player.getMainHandItem().getItem() == ModItems.MAGIC_STICK;
				if (valid && state.focusType() == FocusType.SELF && !player.isShiftKeyDown()) {
					valid = false;
				}
				if (!valid) {
					endFocus(player);
					player.displayClientMessage(Component.literal("§c诱导条件不满足，已结束"), true);
				}
			}

			cleanupExpiredMarks(server);

			if (server.getTickCount() % 5 == 0) {
				autoMarkEntitiesLookingAtHolders(server);
			}

			// 能量管理：各玩家独立
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				FocusState state = playerFocusStates.get(player.getUUID());
				if (state == null) continue;
				Entity focus = findEntity(server, state.focusEntityId());
				if (focus == null || !focus.isAlive()) continue;

				int stage = getPlayerStage(player);
				int markedCount = getMarkCount(player.getUUID());
				double drainRate = GazeConfig.getInstance().getEnergyDrain(stage);
				double energyCost = markedCount * drainRate / 20.0;
				double currentEnergy = playerEnergy.getOrDefault(player.getUUID(), GazeConfig.getInstance().maxEnergy);
				currentEnergy -= energyCost;
				if (currentEnergy <= 0) {
					endFocus(player);
					player.displayClientMessage(Component.literal("§c能量耗尽，诱导结束"), true);
				} else {
					playerEnergy.put(player.getUUID(), currentEnergy);
				}
			}

			// 能量回复
			for (Map.Entry<UUID, Double> entry : playerEnergy.entrySet()) {
				ServerPlayer p = server.getPlayerList().getPlayer(entry.getKey());
				if (p == null) continue;
				if (!playerFocusStates.containsKey(p.getUUID())) {
					double regenRate = GazeConfig.getInstance().getEnergyRegen(getPlayerStage(p));
					double newEnergy = entry.getValue() + regenRate / 20.0;
					if (newEnergy > GazeConfig.getInstance().maxEnergy) newEnergy = GazeConfig.getInstance().maxEnergy;
					playerEnergy.put(p.getUUID(), newEnergy);
				}
			}

			// 每 5 tick 同步能量
			globalEnergySyncTick++;
			if (globalEnergySyncTick >= 5) {
				globalEnergySyncTick = 0;
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					if (player.getMainHandItem().getItem() == ModItems.MAGIC_STICK) {
						double current = playerEnergy.getOrDefault(player.getUUID(), GazeConfig.getInstance().maxEnergy);
						double max = GazeConfig.getInstance().maxEnergy;
						ServerPlayNetworking.send(player, new EnergySyncPacket(current, max));
					}
				}
			}

			// 每 tick 递增粒子计数器
			// 每 tick 递增粒子计数器
			particleTickCounter++;
			if (particleTickCounter >= 15) {
				particleTickCounter = 0;
				for (ServerPlayer player : server.getPlayerList().getPlayers()) {
					Map<UUID, Long> marks = playerMarkedEntities.get(player.getUUID());
					if (marks == null || marks.isEmpty()) continue;
					for (UUID uuid : marks.keySet()) {
						Entity e = findEntity(server, uuid);
						if (e instanceof LivingEntity living && living.isAlive()) {
							ServerPlayNetworking.send(player, new MarkParticleS2CPacket(living.position()));
						}
					}
				}
			}





			// 吸引逻辑
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				FocusState state = playerFocusStates.get(player.getUUID());
				if (state == null) continue;
				Entity focus = findEntity(server, state.focusEntityId());
				if (focus == null || !focus.isAlive()) continue;
				Vec3 focusPos = focus.position();
				double attractRadius = getAttractRadiusFromStage(getPlayerStage(player));
				Map<UUID, Long> marks = playerMarkedEntities.get(player.getUUID());
				if (marks == null || marks.isEmpty()) continue;
				for (UUID uuid : marks.keySet()) {
					Entity e = findEntity(server, uuid);
					if (e instanceof LivingEntity living && living.isAlive() && !living.getUUID().equals(state.focusEntityId())) {
						if (living.position().distanceToSqr(focusPos) <= attractRadius * attractRadius) {
							living.lookAt(EntityAnchorArgument.Anchor.EYES, focusPos);
						}
					}
				}
			}


		});

//		LOGGER.info("GazeGuidance initialized with energy system. Press I (creative mode) to config stages.");

			//==============生成环================//
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 10 != 0) return; // 每 10 tick 生成一次
			Level world = server.getLevel(Level.OVERWORLD);
			if (!(world instanceof ServerLevel serverWorld)) return;
			long tick = server.getTickCount();
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				// 1. 检查粒子显示开关是否被禁用
				if (PARTICLES_DISABLED.contains(player.getUUID())) continue;
				// 2. 获取玩家阶段，只有 stage 7 才显示粒子环（与图片逻辑对齐）
				int stage = getPlayerStage(player);
				if (stage != 7) continue;

				boolean isSpecial = SPECIAL_NAMES.contains(player.getName().getString());
				for (ParticleRingConfig config : PARTICLE_RINGS) {
					boolean match = (config.onlyForPlayer != null && config.onlyForPlayer.equals(player.getName().getString()))
							|| (config.onlyForSpecial && isSpecial);
					if (!match) continue;
					spawnCustomRingParticle(serverWorld, player, config, tick);
				}
			}
		});


		// 每秒检查所有玩家阶段变化，并推送 StrengthPacket 给手持魔法棒的玩家
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % 20 != 0) return; // 每秒一次
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				ItemStack mainHand = player.getMainHandItem();
				if (mainHand.getItem() != ModItems.MAGIC_STICK) continue; // 只处理手持魔法棒的玩家

				int newStage = getPlayerStage(player);
				UUID uuid = player.getUUID();
				Integer lastStage = lastSentStage.get(uuid);
				if (lastStage == null || lastStage != newStage) {
					// 阶段变化，发送 StrengthPacket
					sendStageIfChanged(player, newStage);
					lastSentStage.put(uuid, newStage);
				}
			}
		});


	}

	// 结束诱导
	private static void endFocus(Player player) {
		FocusState state = playerFocusStates.remove(player.getUUID());
		if (state == null) {
			return;
		}

		Long startTime = focusStartTime.get(player.getUUID());
		long duration = 0;
		if (startTime != null) {
			duration = player.level().getGameTime() - startTime;
			focusStartTime.remove(player.getUUID());
		}
		if (duration >= 40) {
			lastFocusEndTime.put(player.getUUID(), player.level().getGameTime());
			player.displayClientMessage(Component.literal("§e诱导结束，进入5秒冷却"), true);
		} else {
			player.displayClientMessage(Component.literal("§7诱导结束（持续时间过短，无冷却）"), true);
		}

		if (state.focusType() == FocusType.STATIC) {
			Entity old = findEntity(player.getServer(), state.focusEntityId());
			if (old instanceof ArmorStand) old.discard();
		}

		clearMarksForPlayer(player.getUUID());

		if (player instanceof ServerPlayer sp) {
			ServerPlayNetworking.send(sp, new FocusStatusPacket(false));
			syncMarkedState(sp);
		}
	}

	private static void cleanupPlayerState(Player player) {
		FocusState state = playerFocusStates.remove(player.getUUID());
		if (state != null && state.focusType() == FocusType.STATIC) {
			Entity old = findEntity(player.getServer(), state.focusEntityId());
			if (old instanceof ArmorStand) old.discard();
		}
		clearMarksForPlayer(player.getUUID());
		focusStartTime.remove(player.getUUID());
		lastSentStage.remove(player.getUUID());
	}

	private static void setTemporaryFocus(Player player, Level world, boolean self) {
		long now = world.getGameTime();
		Long lastEnd = lastFocusEndTime.get(player.getUUID());
		if (lastEnd != null && now - lastEnd < COOLDOWN_TICKS) {
			long remaining = (COOLDOWN_TICKS - (now - lastEnd)) / 20;
			player.displayClientMessage(Component.literal("§c诱导冷却中，还需 " + remaining + " 秒"), true);
			return;
		}

		if (playerFocusStates.containsKey(player.getUUID())) {
			player.displayClientMessage(Component.literal("§c你已经有一个诱导焦点，请先结束"), true);
			return;
		}

		ServerLevel serverWorld = (ServerLevel) world;

		// 初始化能量
		double maxEnergy = GazeConfig.getInstance().maxEnergy;
		playerEnergy.compute(player.getUUID(), (uuid, energy) ->
				energy == null ? maxEnergy : Math.max(0.0, Math.min(energy, maxEnergy)));

		int stage = getPlayerStage(player);
		if (player instanceof ServerPlayer sp) {
			sendStageIfChanged(sp, stage);
		}

		if (self) {
			playerFocusStates.put(player.getUUID(), new FocusState(player.getUUID(), FocusType.SELF));
			player.displayClientMessage(Component.literal("诱导开启 (自己)"), true);
		} else {
			double placementRange = 20.0;
			Entity targetEntity = getTargetEntity(player, placementRange);
			if (targetEntity != null) {
				playerFocusStates.put(player.getUUID(), new FocusState(targetEntity.getUUID(), FocusType.ENTITY));
				player.displayClientMessage(Component.literal("诱导开启 (实体)"), true);
			} else {
				Vec3 hitPos = getPlayerLookBlockPosition(player, placementRange);
				if (hitPos != null) {
					ArmorStand focus = new ArmorStand(EntityType.ARMOR_STAND, serverWorld);
					focus.setInvisible(true);
					focus.setInvulnerable(true);
					focus.setNoGravity(true);
					focus.setPos(hitPos.x, hitPos.y, hitPos.z);
					serverWorld.addFreshEntity(focus);
					playerFocusStates.put(player.getUUID(), new FocusState(focus.getUUID(), FocusType.STATIC));
					if (player instanceof ServerPlayer sp) {
						ServerPlayNetworking.send(sp, new ParticlePacket(hitPos));
					}
					player.displayClientMessage(Component.literal("诱导开启 (静态点)"), true);
				} else {
					player.displayClientMessage(Component.literal("无法诱导，请对准实体或方块"), true);
					return;
				}
			}
		}
		if (player instanceof ServerPlayer sp) {
			ServerPlayNetworking.send(sp, new FocusStatusPacket(true));
			ServerPlayNetworking.send(sp, new EnergySyncPacket(playerEnergy.getOrDefault(player.getUUID(), maxEnergy), maxEnergy));
		}
		focusStartTime.put(player.getUUID(), world.getGameTime());
	}

	private static Map<UUID, Long> getMarks(UUID playerUuid) {
		return playerMarkedEntities.computeIfAbsent(playerUuid, key -> new ConcurrentHashMap<>());
	}

	private static int getMarkCount(UUID playerUuid) {
		Map<UUID, Long> marks = playerMarkedEntities.get(playerUuid);
		return marks == null ? 0 : marks.size();
	}

	private static void syncMarkedState(ServerPlayer player) {
		List<MarkedListPacket.Entry> entries = new ArrayList<>();
		Map<UUID, Long> marks = playerMarkedEntities.get(player.getUUID());
		if (marks != null) {
			for (UUID entityUuid : marks.keySet()) {
				Entity entity = findEntity(player.getServer(), entityUuid);
				entries.add(new MarkedListPacket.Entry(
						entity == null ? "未知实体" : entity.getName().getString(),
						tag_pitch.tagForEntity(entity)));
			}
		}
		ServerPlayNetworking.send(player, new MarkCountPacket(entries.size()));
		ServerPlayNetworking.send(player, new MarkedListPacket(entries));
	}

	private static void addMark(UUID playerUuid, UUID entityUuid, long expiryTime) {
		getMarks(playerUuid).put(entityUuid, expiryTime);
		markedEntityOwners.put(entityUuid, playerUuid);
	}

	private static void removeMark(UUID playerUuid, UUID entityUuid) {
		Map<UUID, Long> marks = playerMarkedEntities.get(playerUuid);
		if (marks != null) {
			marks.remove(entityUuid);
			if (marks.isEmpty()) {
				playerMarkedEntities.remove(playerUuid);
			}
		}
		markedEntityOwners.remove(entityUuid, playerUuid);
	}

	private static void clearMarksForPlayer(UUID playerUuid) {
		Map<UUID, Long> marks = playerMarkedEntities.remove(playerUuid);
		if (marks == null) {
			return;
		}
		for (UUID entityUuid : marks.keySet()) {
			markedEntityOwners.remove(entityUuid, playerUuid);
		}
	}

	private static void cleanupExpiredMarks(MinecraftServer server) {
		long now = getServerTime(server);
		for (Map.Entry<UUID, Map<UUID, Long>> playerEntry : new ArrayList<>(playerMarkedEntities.entrySet())) {
			UUID playerUuid = playerEntry.getKey();
			Map<UUID, Long> marks = playerEntry.getValue();
			boolean removed = false;
			Iterator<Map.Entry<UUID, Long>> iterator = marks.entrySet().iterator();
			while (iterator.hasNext()) {
				Map.Entry<UUID, Long> mark = iterator.next();
				Entity entity = findEntity(server, mark.getKey());
				if (mark.getValue() <= now || entity == null || !entity.isAlive()) {
					iterator.remove();
					markedEntityOwners.remove(mark.getKey(), playerUuid);
					removed = true;
				}
			}
			if (marks.isEmpty()) {
				playerMarkedEntities.remove(playerUuid);
			}
			if (removed) {
				ServerPlayer player = server.getPlayerList().getPlayer(playerUuid);
				if (player != null) {
					syncMarkedState(player);
				}
			}
		}
	}

	private static void autoMarkEntitiesLookingAtHolders(MinecraftServer server) {
		long expiryTime = getServerTime(server) + 1200;
		for (ServerPlayer holder : server.getPlayerList().getPlayers()) {
			if (holder.getMainHandItem().getItem() != ModItems.MAGIC_STICK) continue;
			if (holder.getTags().contains("Silenced")) continue;

			int stage = getPlayerStage(holder);
			int maxMarks = getMaxMarkedCount(stage);
			Map<UUID, Long> marks = getMarks(holder.getUUID());

			ServerLevel world = holder.level();
			AABB searchBox = holder.getBoundingBox().inflate(30.0);
			for (LivingEntity entity : world.getEntitiesOfClass(LivingEntity.class, searchBox,
					e -> e.isAlive() && !e.getUUID().equals(holder.getUUID()))) {
				UUID entityUuid = entity.getUUID();
				if (marks.containsKey(entityUuid)) {
					addMark(holder.getUUID(), entityUuid, expiryTime);
					continue;
				}
				UUID owner = markedEntityOwners.get(entityUuid);
				if (owner != null && !owner.equals(holder.getUUID())) continue;
				if (marks.size() >= maxMarks) break;
				if (!canEntitySeePlayer(entity, holder, 30.0)) continue;

				addMark(holder.getUUID(), entityUuid, expiryTime);
				sendStageIfChanged(holder, stage);
				syncMarkedState(holder);
			}
		}
	}

	private static boolean canEntitySeePlayer(LivingEntity entity, ServerPlayer player, double maxRange) {
		Vec3 start = entity.getEyePosition();
		Vec3 target = player.getEyePosition();
		if (start.distanceToSqr(target) > maxRange * maxRange) {
			return false;
		}
		Vec3 toPlayer = target.subtract(start).normalize();
		if (entity.getViewVector(1.0F).dot(toPlayer) < 0.75D) {
			return false;
		}
		BlockHitResult blockHit = entity.level().clip(new ClipContext(start, target,
				ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
		return blockHit.getType() == HitResult.Type.MISS || blockHit.getLocation().distanceToSqr(start) >= target.distanceToSqr(start) - 0.01D;
	}

	private static Entity findEntity(MinecraftServer server, UUID entityUuid) {
		if (server == null || entityUuid == null) {
			return null;
		}
		for (ServerLevel world : server.getAllLevels()) {
			Entity entity = world.getEntity(entityUuid);
			if (entity != null) {
				return entity;
			}
		}
		return null;
	}

	private static long getServerTime(MinecraftServer server) {
		ServerLevel world = server.overworld();
		return world == null ? server.getTickCount() : world.getGameTime();
	}

	private static Entity getTargetEntity(Player player, double maxRange) {
		Level world = player.level();
		Vec3 start = player.getEyePosition();
		Vec3 direction = player.getViewVector(1.0f);
		Vec3 end = start.add(direction.scale(maxRange));

		BlockHitResult blockHit = world.clip(new ClipContext(start, end,
				ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		double blockDistSq = blockHit.getLocation().distanceToSqr(start);

		AABB searchBox = player.getBoundingBox().expandTowards(direction.scale(maxRange)).inflate(1.0);
		Entity closest = null;
		double closestDistSq = maxRange * maxRange;

		for (Entity entity : world.getEntities(player, searchBox,
				e -> e instanceof LivingEntity && e.isAlive())) {
			Vec3 hitPos = entity.getBoundingBox().clip(start, end).orElse(null);
			if (hitPos != null) {
				double distSq = start.distanceToSqr(hitPos);
				if (distSq < closestDistSq && distSq < blockDistSq) {
					closestDistSq = distSq;
					closest = entity;
				}
			}
		}
		return closest;
	}

	private static Vec3 getPlayerLookBlockPosition(Player player, double maxDistance) {
		Vec3 start = player.getEyePosition();
		Vec3 direction = player.getViewVector(1.0f);
		Vec3 end = start.add(direction.scale(maxDistance));
		BlockHitResult result = player.level().clip(new ClipContext(start, end,
				ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		return result.getType() == HitResult.Type.BLOCK ? result.getLocation() : null;
	}


						//===================粒子效果=======================//
	public static class ParticleRingConfig {
		public final String name;
		public final double radius;            // 三叶草半径（形状大小）
		public final double sphereRadius;      // 球面半径（环中心到球心的距离）
		public final double rotationSpeed;     // 自转速度（度/秒）
		public final ParticleOptions particleEffect;
		public final int particleCount;
		public final double speedFactor;       // 速度因子（可忽略）
		public final double sphereCenterOffsetX;   // 球心 X 轴偏移（相对于玩家腰部）
		public final double sphereCenterOffsetY;   // 球心 Y 轴偏移（正向上）
		public final double sphereCenterOffsetZ;   // 球心 Z 轴偏移（正向前）
		public final float yaw;                 // 环中心方向偏航角（度，绕 Y 轴）
		public final float pitch;               // 环中心方向俯仰角（度，绕 X 轴）
		public final String onlyForPlayer;      // 指定玩家名，区分大小写
		public final boolean onlyForSpecial;    // 是否为特殊名字玩家

		public ParticleRingConfig(String name, double radius, double sphereRadius, double rotationSpeed,
								  ParticleOptions particleEffect, int particleCount, double speedFactor,
								  double sphereCenterOffsetX, double sphereCenterOffsetY, double sphereCenterOffsetZ,
								  float yaw, float pitch, String onlyForPlayer,boolean onlyForSpecial) {
			this.name = name;
			this.radius = radius;
			this.sphereRadius = sphereRadius;
			this.rotationSpeed = rotationSpeed;
			this.particleEffect = particleEffect;
			this.particleCount = particleCount;
			this.speedFactor = speedFactor;
			this.sphereCenterOffsetX = sphereCenterOffsetX;
			this.sphereCenterOffsetY = sphereCenterOffsetY;
			this.sphereCenterOffsetZ = sphereCenterOffsetZ;
			this.yaw = yaw;
			this.pitch = pitch;
			this.onlyForPlayer = onlyForPlayer;
			this.onlyForSpecial = onlyForSpecial;
		}
	}

	private static final List<ParticleRingConfig> PARTICLE_RINGS = new ArrayList<>();

	static {
		// 主环（白色，半径0.6，腰部，不旋转）
//		PARTICLE_RINGS.add(new ParticleRingConfig("main", 0.6, 0.0, 0.0, ParticleTypes.GLOW, 32, 0.0,0.0f,0,0,0));
		// 第二环（红色，半径0.9，腰部偏上，逆时针旋转30度/秒）
		PARTICLE_RINGS.add(new ParticleRingConfig("ice", 0.8, 5, 0, ParticleTypes.GLOW, 30, 0.0, 0.0f, 0.0f, 0.0, 130,45,"Ice_in_North",false));
		PARTICLE_RINGS.add(new ParticleRingConfig("ice", 0.8, 5, 0, ParticleTypes.GLOW, 30, 0.0, 0.0f, 0.0f, 0.0, -130,45,"Ice_in_North",false));
		// 第三环（绿色，半径1.2，头部高度，顺时针45度/秒）
		PARTICLE_RINGS.add(new ParticleRingConfig("ice", 2, 2, 0.5, ParticleTypes.END_ROD, 60, 0.0, 0.0f, 0, 0.0f, 180,-10,"Ice_in_North",false));
	}
	private static void spawnCustomRingParticle(ServerLevel world, ServerPlayer player, ParticleRingConfig config, long tick) {




		// 1. 球心 = 玩家腰部 + 自定义偏移（绝对坐标）
		Vec3 playerCenter = player.position().add(0, player.getBbHeight() * 0.5, 0);
		Vec3 sphereCenter = playerCenter.add(config.sphereCenterOffsetX, config.sphereCenterOffsetY, config.sphereCenterOffsetZ);

		// 2. 计算玩家水平朝向（忽略俯仰）
		Vec3 lookVec = player.getViewVector(1.0f);
		Vec3 forward = new Vec3(lookVec.x, 0, lookVec.z).normalize();

		// 3. 根据玩家水平朝向 + 自定义偏航/俯仰，计算环中心的方向
		// 使用四元数旋转：先绕Y轴旋转 yaw，再绕新的右轴旋转 pitch
		org.joml.Quaternionf quat = new org.joml.Quaternionf();
		// 绕Y轴旋转 yaw
		quat.rotateY((float) Math.toRadians(config.yaw));
		// 应用旋转到 forward 向量
		org.joml.Vector3f dirVec = new org.joml.Vector3f((float) forward.x, 0, (float) forward.z).normalize();
		quat.transform(dirVec);
		// 计算右轴（用于俯仰旋转）
		org.joml.Vector3f rightVec = new org.joml.Vector3f(-dirVec.z, 0, dirVec.x).normalize();
		// 绕右轴旋转 pitch
		org.joml.Quaternionf quatPitch = new org.joml.Quaternionf().rotateAxis((float) Math.toRadians(config.pitch), rightVec.x, rightVec.y, rightVec.z);
		quatPitch.transform(dirVec);
		Vec3 direction = new Vec3(dirVec.x, dirVec.y, dirVec.z).normalize();

		// 4. 环中心 = 球心 + 方向 * 球面半径
		Vec3 ringCenter = sphereCenter.add(direction.scale(config.sphereRadius));

		// 5. 法线方向：从环中心指向球心
		Vec3 normal = sphereCenter.subtract(ringCenter).normalize();

		// 6. 构建局部基向量（使圆环平面垂直于法线）
		Vec3 worldUp = new Vec3(0, 1, 0);
		Vec3 localRight = worldUp.cross(normal).normalize();
		if (localRight.lengthSqr() < 1e-6) { // 法线平行于世界Y轴时
			localRight = new Vec3(1, 0, 0);
		}
		Vec3 localUp = normal.cross(localRight).normalize();

		// 7. 自转角度
		double angleRad = Math.toRadians((tick / 20.0) * config.rotationSpeed);

		// 8. 生成粒子
		for (int i = 0; i < config.particleCount; i++) {
			double offsetAngle = 2 * Math.PI * i / config.particleCount;
			double theta = offsetAngle + angleRad;
			double r = config.radius * Math.abs(Math.cos(3 * theta)); // 三叶草半径
			double xLocal = r * Math.cos(theta);
			double yLocal = r * Math.sin(theta);
			// 世界坐标 = 环中心 + xLocal*localRight + yLocal*localUp
			double x = ringCenter.x + xLocal * localRight.x + yLocal * localUp.x;
			double y = ringCenter.y + xLocal * localRight.y + yLocal * localUp.y;
			double z = ringCenter.z + xLocal * localRight.z + yLocal * localUp.z;

			world.sendParticles(config.particleEffect, x, y, z, 1, 0, 0, 0, 0.0);
		}
	}
}
