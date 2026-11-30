package com.kuilunfuzhe.monvhua;

import com.google.gson.JsonObject;
import com.kuilunfuzhe.monvhua.item.config.*;
import com.kuilunfuzhe.monvhua.item.through.ThroughItem;
import com.kuilunfuzhe.monvhua.network.secret.SecretPackets;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.kuilunfuzhe.monvhua.command.*;
import com.kuilunfuzhe.monvhua.command.mirror.MirrorCommand;
import com.kuilunfuzhe.monvhua.command.mirror.MirrorDataStore;
import com.kuilunfuzhe.monvhua.config.BodyPoseDefaultsConfig;
import com.kuilunfuzhe.monvhua.config.GlobalConfigManager;
import com.kuilunfuzhe.monvhua.effect.DisplayOnlyEffect;
import com.kuilunfuzhe.monvhua.entity.ModBlockEntities;
import com.kuilunfuzhe.monvhua.entity.ModEntities;
import com.kuilunfuzhe.monvhua.event.tag_pitch;
import com.kuilunfuzhe.monvhua.features.action.ActionConfig;
import com.kuilunfuzhe.monvhua.features.action.ActionEngine;
import com.kuilunfuzhe.monvhua.features.action.ActionExecutor;
import com.kuilunfuzhe.monvhua.features.action.TimelineScheduler;
import com.kuilunfuzhe.monvhua.features.area_tip.AreaTipFeature;
import com.kuilunfuzhe.monvhua.features.activity.UiActivityServer;
import com.kuilunfuzhe.monvhua.features.binding.PlayerBindingFeature;
import com.kuilunfuzhe.monvhua.features.block.body.BodyPartManager;
import com.kuilunfuzhe.monvhua.features.carryentity.CarryEvents;
import com.kuilunfuzhe.monvhua.features.evil_eyes.Evil_Eyes;
import com.kuilunfuzhe.monvhua.features.dissolve.DissolveFeature;
import com.kuilunfuzhe.monvhua.features.evil_eyes.ViewingModeBlocker;
import com.kuilunfuzhe.monvhua.features.evil_eyes.server.CameraWatchManager;
import com.kuilunfuzhe.monvhua.features.guidance.Gazeguidance;
import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import com.kuilunfuzhe.monvhua.features.hot_backpack_save.HotBackpackSaveFeature;
import com.kuilunfuzhe.monvhua.features.imitate.ImitateManager;
import com.kuilunfuzhe.monvhua.features.injured_and_bleeding.InjuredBleedingFeature;
import com.kuilunfuzhe.monvhua.features.paint.PaintOverlayFeature;
import com.kuilunfuzhe.monvhua.features.paint.PaintBucketBlock;
import com.kuilunfuzhe.monvhua.features.portal.PortalItems;
import com.kuilunfuzhe.monvhua.features.plant.PlantMagic;
import com.kuilunfuzhe.monvhua.features.possession.PossessionFeature;
import com.kuilunfuzhe.monvhua.item.ModItemGroups;
import com.kuilunfuzhe.monvhua.item.area_tip.AreaTipItems;
import com.kuilunfuzhe.monvhua.item.block_hole.BlockHoleItems;
import com.kuilunfuzhe.monvhua.item.gazeguidance.ModItems;
import com.kuilunfuzhe.monvhua.item.chestlink.ChestLinkItems;
import com.kuilunfuzhe.monvhua.item.commandpanel.CommandPanelItems;
import com.kuilunfuzhe.monvhua.item.gravity.GravityItems;
import com.kuilunfuzhe.monvhua.item.imitate.ImitateItem;
import com.kuilunfuzhe.monvhua.item.mirror.mirror_of_then_and_now;
import com.kuilunfuzhe.monvhua.item.paint.PaintItems;
import com.kuilunfuzhe.monvhua.item.plant.PlantMagicItems;
import com.kuilunfuzhe.monvhua.item.swing.SwingAssemblyItems;
import com.kuilunfuzhe.monvhua.features.swing.SwingAssembly;
import com.kuilunfuzhe.monvhua.command.SwingCommand;
import com.kuilunfuzhe.monvhua.item.modblock.ModBlocks;
import com.kuilunfuzhe.monvhua.item.modblock.moditems.Assembly_ModItems;
import com.kuilunfuzhe.monvhua.network.ModNetworking;
import com.kuilunfuzhe.monvhua.features.commandpanel.CommandPanelServer;
import com.kuilunfuzhe.monvhua.network.bodypose.ApplySkeletalPoseC2SPacket;
import com.kuilunfuzhe.monvhua.network.bodypose.PlacePosedBodyC2SPacket;
import com.kuilunfuzhe.monvhua.network.bodypose.PlacePoseEditorItemsC2SPacket;
import com.kuilunfuzhe.monvhua.network.bodypose.PlaceTrueSkeletalBodyC2SPacket;
import com.kuilunfuzhe.monvhua.network.bodypose.UpdateBodyPoseDefaultsC2SPacket;
import com.kuilunfuzhe.monvhua.network.bodypose.UpdatePlacedBodyPoseC2SPacket;
import com.kuilunfuzhe.monvhua.network.camerawatch.*;
import com.kuilunfuzhe.monvhua.network.drawingboard.DrawingBoardPackets;
import com.kuilunfuzhe.monvhua.network.evil_eyes.EvilEyesPackets.*;
import com.kuilunfuzhe.monvhua.network.floating.FloatingEnergySyncS2CPacket;
import com.kuilunfuzhe.monvhua.network.floating.FloatingPackets;
import com.kuilunfuzhe.monvhua.network.floating.FullWitchTagSyncS2CPacket;
import com.kuilunfuzhe.monvhua.network.gazeguidance.*;
import com.kuilunfuzhe.monvhua.network.general_stage.GeneralStagePackets.*;
import com.kuilunfuzhe.monvhua.network.imitate.ImitateConfigS2CPacket;
import com.kuilunfuzhe.monvhua.network.imitate.ImitateSelectPacket;
import com.kuilunfuzhe.monvhua.network.imitate.AreaImitateSelectPacket;
import com.kuilunfuzhe.monvhua.network.imitate.RequestImitateConfigC2SPacket;
import com.kuilunfuzhe.monvhua.network.imitate.RequestSilenceTargetsC2SPacket;
import com.kuilunfuzhe.monvhua.network.imitate.ResetCooldownsS2CPacket;
import com.kuilunfuzhe.monvhua.network.imitate.SilenceEffect;
import com.kuilunfuzhe.monvhua.network.imitate.SilenceEffectS2CPacket;
import com.kuilunfuzhe.monvhua.network.imitate.SilenceServerManager;
import com.kuilunfuzhe.monvhua.network.imitate.SilencePacket;
import com.kuilunfuzhe.monvhua.network.imitate.SilenceTargetsS2CPacket;
import com.kuilunfuzhe.monvhua.network.imitate.SoundWavePacket;
import com.kuilunfuzhe.monvhua.network.imitate.UpdateImitateConfigC2SPacket;
import com.kuilunfuzhe.monvhua.network.action.ActionPackets.*;
import com.kuilunfuzhe.monvhua.network.mirror.MirrorPackets.ChargeC2S;
import com.kuilunfuzhe.monvhua.network.mirror.MirrorPackets.ConfigS2C;
import com.kuilunfuzhe.monvhua.network.mirror.MirrorPackets.ConfigUpdateC2S;
import com.kuilunfuzhe.monvhua.network.mirror.MirrorPackets.StateS2C;
import com.kuilunfuzhe.monvhua.network.mirror.MirrorPackets.ToggleC2S;
import com.kuilunfuzhe.monvhua.network.mirror.MirrorPackets.RequestConfigC2S;
import com.kuilunfuzhe.monvhua.network.openback.CarryEntityPayload;
import com.kuilunfuzhe.monvhua.network.openback.OpenOtherInventoryPayload;
import com.kuilunfuzhe.monvhua.network.openback.PlaceCarriedEntityPayload;
import com.kuilunfuzhe.monvhua.network.paint.PaintOverlayPackets;
import com.kuilunfuzhe.monvhua.network.plant.PlantMagicPackets;
import com.kuilunfuzhe.monvhua.network.through.RequestThroughConfigC2SPacket;
import com.kuilunfuzhe.monvhua.network.through.ThroughConfigS2CPacket;
import com.kuilunfuzhe.monvhua.network.through.ThroughConfigUpdateC2SPacket;
import com.kuilunfuzhe.monvhua.network.playerlist.PlayerListRestrictS2CPacket;
import com.kuilunfuzhe.monvhua.network.through.ThroughStateS2CPacket;
import com.kuilunfuzhe.monvhua.screen.ModScreenHandlers;
import com.kuilunfuzhe.monvhua.screen.openback.OtherPlayerInventoryScreenHandler;
import com.kuilunfuzhe.monvhua.screen.openback.OtherPlayerInventoryScreenHandlerFactory;
import com.kuilunfuzhe.monvhua.sound.ModSounds;
import com.kuilunfuzhe.monvhua.features.fantasy.FantasyManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.resource.featuretoggle.FeatureSet;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import com.kuilunfuzhe.monvhua.event.ServerTickHandler;

public class MonvhuaMod implements ModInitializer {
    public static final String MOD_ID = "monvhua";
    public static final String OBJECTIVE_NAME = "monvhua";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    // ===== 魔女化效果系统 =====
    public static final EnumMap<WitchRole, EnumMap<WitchStage, RegistryEntry<StatusEffect>>> EFFECTS =
            new EnumMap<>(WitchRole.class);
    private static final Map<UUID, RegistryEntry<StatusEffect>> lastEffect = new HashMap<>();

    // 腐化阶段随机调度
    private static final Random RANDOM = new Random();
    private static final Map<UUID, List<String>> pendingTainted = new HashMap<>();
    private static final Map<UUID, Integer> pendingTaintedDelay = new HashMap<>();

    // 飘浮飞行能力追踪
    private static final Set<UUID> floatingPlayers = new HashSet<>();

    // ===== 漂浮魔法系统（服务端）=====
    public static final Set<UUID> floatingPlayersServer = new HashSet<>();

    // ===== 千里眼共享状态 =====
    public static ScreenHandlerType<OtherPlayerInventoryScreenHandler> OTHER_INVENTORY_HANDLER =
            new ScreenHandlerType<>(OtherPlayerInventoryScreenHandler::new, FeatureSet.empty());
    public static final Map<ServerPlayerEntity, ServerPlayerEntity> VIEWING_MAP = new ConcurrentHashMap<>();
    public static final Map<UUID, String> VIEW_MODE_PREFERENCE = new ConcurrentHashMap<>();
    public static final Map<UUID, String> VIEW_LOGIC_PREFERENCE = new ConcurrentHashMap<>();

    private int tickCounter = 0;

    @Override
    public void onInitialize() {
        com.kuilunfuzhe.monvhua.features.kl1.Kl1Integration.initialize();
        com.kuilunfuzhe.monvhua.features.daynight.DayNightFeature.initialize();
        // ===== 1. 注册 112 个 DisplayOnlyEffect 实例 =====
        int count = 0;
        for (WitchRole role : WitchRole.values()) {
            EnumMap<WitchStage, RegistryEntry<StatusEffect>> roleMap = new EnumMap<>(WitchStage.class);
            for (WitchStage stage : WitchStage.values()) {
                String effectId = role.id + "_" + stage.id;
                RegistryEntry<StatusEffect> holder = Registry.registerReference(
                        Registries.STATUS_EFFECT,
                        Identifier.of(MOD_ID, effectId),
                        new DisplayOnlyEffect(stage.category, stage.color)
                );
                roleMap.put(stage, holder);
                count++;
            }
            EFFECTS.put(role, roleMap);
        }
        LOGGER.info("[{}] Registered {} role x stage effects.", MOD_ID, count);

        // ===== 2. 网络包注册 =====
        ModNetworking.registerS2CPackets();
        GlobalConfigS2C.register();
        ClairvoyanceEnergyS2C.register();
        OpenUIS2C.register();
        ViewModeS2C.register();
        ViewLogicS2C.register();
        EntityMarkedS2C.register();
        ClairvoyanceGazeAlertS2C.register();
        ToggleImagesS2CPacket.register();
        SelectView.register();
        ForceExitViewS2C.register();
        MarkParticleS2CPacket.register();
        SyncConfigS2CPacket.register();
        EnergySyncPacket.register();
        MarkCountPacket.register();
        FocusStatusPacket.register();
        ParticlePacket.register();
        StrengthPacket.register();
        AnchorParticleS2C.register();
        AnchorListS2C.register();
        SignedItemListS2C.register();
        UnmarkCooldownS2C.register();
        PlayerStageS2C.register();
        ExplosionParticleS2C.register();
        CameraWatchBindS2CPacket.register();
        CameraWatchUnbindS2CPacket.register();
        CameraUpdateS2CPacket.register();
        StateS2C.register();
        ConfigS2C.register();
        ThroughConfigS2CPacket.register();
        ThroughStateS2CPacket.register();

        ModNetworking.registerC2SPackets();
        CommandPanelServer.initialize();
        MarkEntityC2S.register();
        ExitViewC2S.register();
        MagicPacket.register();
        RightClickActionPacket.register();
        RequestConfigC2SPacket.register();
        UpdateConfigC2SPacket.register();
        RequestGlobalConfigC2S.register();
        UpdateGlobalConfigC2S.register();
        PlaceParrotC2S.register();
        AnchorDestroyC2S.register();
        RequestAnchorListC2S.register();
        DeleteSignedItemC2S.register();
        ClearUnmarkCooldownC2S.register();
        OpenOtherInventoryPayload.register();
        CarryEntityPayload.register();
        PlaceCarriedEntityPayload.register();
        PlacePosedBodyC2SPacket.register();
        CameraWatchStartC2SPacket.register();
        CameraWatchStopC2SPacket.register();
        ToggleC2S.register();
        ConfigUpdateC2S.register();
        RequestConfigC2S.register();
        RequestThroughConfigC2SPacket.register();
        ThroughConfigUpdateC2SPacket.register();
        ImitateSelectPacket.register();
        ImitateSelectPacket.registerHandler();
        AreaImitateSelectPacket.register();
        AreaImitateSelectPacket.registerHandler();
        SilencePacket.register();
        RequestSilenceTargetsC2SPacket.register();
        SilenceEffectS2CPacket.register();
        SilenceTargetsS2CPacket.register();
        ResetCooldownsS2CPacket.register();
        DrawingBoardPackets.registerReceivers();
        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (!world.isClient() && player instanceof ServerPlayerEntity serverPlayer && player.isSneaking()
                    && PaintBucketBlock.tryPlaceCarried(serverPlayer, hitResult.getBlockPos().offset(hitResult.getSide()))) {
                return ActionResult.SUCCESS;
            }
            return ActionResult.PASS;
        });

        ServerPlayNetworking.registerGlobalReceiver(ToggleC2S.ID, (packet, context) -> {
            MirrorCommand.toggleViewport(context.player());
        });

        ServerPlayNetworking.registerGlobalReceiver(ChargeC2S.ID, (packet, context) -> {
            context.server().execute(() -> {
                ServerPlayerEntity player = context.player();
                if (player.getMainHandStack().getItem() == mirror_of_then_and_now.MIRROR_ITEM) {
                    if (packet.start()) {
                        MirrorCommand.startCharging(player);
                    } else {
                        MirrorCommand.stopCharging(player);
                    }
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(ConfigUpdateC2S.ID, (packet, context) -> {
            context.server().execute(() -> {
                MirrorConfig newConfig = MirrorConfig.fromJson(packet.json());
                if (newConfig != null) {
                    MirrorConfig.setInstance(newConfig);
                    for (ServerPlayerEntity p : context.server().getPlayerManager().getPlayerList()) {
                        ServerPlayNetworking.send(p, new ConfigS2C(newConfig.toJson()));
                    }
                    if (context.player() != null) {
                        context.player().sendMessage(Text.literal("§a镜子配置已更新并同步"), true);
                    }
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(RequestConfigC2S.ID, (packet, context) -> {
            MirrorConfig config = MirrorConfig.getInstance();
            ServerPlayNetworking.send(context.player(), new ConfigS2C(config.toJson()));
        });

        ServerPlayNetworking.registerGlobalReceiver(RequestThroughConfigC2SPacket.ID, (packet, context) -> {
            ServerPlayNetworking.send(context.player(), new ThroughConfigS2CPacket(ThroughConfig.getInstance().toJson()));
        });

        ServerPlayNetworking.registerGlobalReceiver(PlacePosedBodyC2SPacket.ID, (packet, context) -> {
            context.server().execute(() -> {
                ServerPlayerEntity player = context.player();
                if (!player.isCreative() && !player.hasPermissionLevel(2)) {
                    player.sendMessage(Text.literal("No permission to place posed body model"), true);
                    return;
                }
                if (packet.playerSkin()) {
                    ServerPlayerEntity source = context.server().getPlayerManager().getPlayer(packet.playerName());
                    if (source == null) {
                        player.sendMessage(Text.literal("Player " + packet.playerName() + " is not online"), true);
                        return;
                    }
                    if (packet.fixedBase()) {
                        BodyPartManager.createPosedCombinedDisplayAt(player, new Vec3d(packet.baseX(), packet.baseY(), packet.baseZ()),
                                new ProfileComponent(source.getGameProfile()), packet.slimModel(), packet.poseValues(), packet.bendValues(),
                                packet.offsetX(), packet.offsetY(), packet.offsetZ(),
                                packet.rotationPitch(), packet.rotationYaw(), packet.rotationRoll(), packet.modelScale(), packet.backpackEnabled());
                    } else {
                        BodyPartManager.createPosedCombinedDisplay(player, new ProfileComponent(source.getGameProfile()), packet.slimModel(), packet.poseValues(),
                                packet.bendValues(),
                                packet.offsetX(), packet.offsetY(), packet.offsetZ(),
                                packet.rotationPitch(), packet.rotationYaw(), packet.rotationRoll(), packet.modelScale(), packet.backpackEnabled());
                    }
                } else {
                    if (packet.fixedBase()) {
                        BodyPartManager.createPosedCombinedDisplayAt(player, new Vec3d(packet.baseX(), packet.baseY(), packet.baseZ()),
                                packet.skinName(), packet.slimModel(), packet.poseValues(), packet.bendValues(),
                                packet.offsetX(), packet.offsetY(), packet.offsetZ(),
                                packet.rotationPitch(), packet.rotationYaw(), packet.rotationRoll(), packet.modelScale(), packet.backpackEnabled());
                    } else {
                        BodyPartManager.createPosedCombinedDisplay(player, packet.skinName(), packet.slimModel(), packet.poseValues(),
                                packet.bendValues(),
                                packet.offsetX(), packet.offsetY(), packet.offsetZ(),
                                packet.rotationPitch(), packet.rotationYaw(), packet.rotationRoll(), packet.modelScale(), packet.backpackEnabled());
                    }
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(PlaceTrueSkeletalBodyC2SPacket.ID, (packet, context) -> {
            context.server().execute(() -> {
                ServerPlayerEntity player = context.player();
                if (!player.isCreative() && !player.hasPermissionLevel(2)) {
                    player.sendMessage(Text.literal("No permission to place true skeletal body model"), true);
                    return;
                }
                if (packet.playerSkin()) {
                    ServerPlayerEntity source = context.server().getPlayerManager().getPlayer(packet.playerName());
                    if (source == null) {
                        player.sendMessage(Text.literal("Player " + packet.playerName() + " is not online"), true);
                        return;
                    }
                    if (packet.fixedBase()) {
                        BodyPartManager.createTrueSkeletalCombinedDisplayAt(player, new Vec3d(packet.baseX(), packet.baseY(), packet.baseZ()),
                                new ProfileComponent(source.getGameProfile()), packet.slimModel(), packet.bones(),
                                packet.offsetX(), packet.offsetY(), packet.offsetZ(),
                                packet.rotationPitch(), packet.rotationYaw(), packet.rotationRoll(), packet.modelScale(), packet.backpackEnabled());
                    } else {
                        BodyPartManager.createTrueSkeletalCombinedDisplay(player, new ProfileComponent(source.getGameProfile()), packet.slimModel(), packet.bones(),
                                packet.offsetX(), packet.offsetY(), packet.offsetZ(),
                                packet.rotationPitch(), packet.rotationYaw(), packet.rotationRoll(), packet.modelScale(), packet.backpackEnabled());
                    }
                } else {
                    if (packet.fixedBase()) {
                        BodyPartManager.createTrueSkeletalCombinedDisplayAt(player, new Vec3d(packet.baseX(), packet.baseY(), packet.baseZ()),
                                packet.skinName(), packet.slimModel(), packet.bones(),
                                packet.offsetX(), packet.offsetY(), packet.offsetZ(),
                                packet.rotationPitch(), packet.rotationYaw(), packet.rotationRoll(), packet.modelScale(), packet.backpackEnabled());
                    } else {
                        BodyPartManager.createTrueSkeletalCombinedDisplay(player, packet.skinName(), packet.slimModel(), packet.bones(),
                                packet.offsetX(), packet.offsetY(), packet.offsetZ(),
                                packet.rotationPitch(), packet.rotationYaw(), packet.rotationRoll(), packet.modelScale(), packet.backpackEnabled());
                    }
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(PlacePoseEditorItemsC2SPacket.ID, (packet, context) -> {
            context.server().execute(() -> {
                ServerPlayerEntity player = context.player();
                if (!player.isCreative() && !player.hasPermissionLevel(2)) {
                    player.sendMessage(Text.literal("No permission to place pose editor items"), true);
                    return;
                }
                if (packet.fixedBase()) {
                    BodyPartManager.createPoseEditorItemDisplays(player, packet.items(), new Vec3d(packet.baseX(), packet.baseY(), packet.baseZ()));
                } else {
                    BodyPartManager.createPoseEditorItemDisplays(player, packet.items());
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(ApplySkeletalPoseC2SPacket.ID, (packet, context) -> {
            context.server().execute(() -> {
                ServerPlayerEntity player = context.player();
                if (!player.isCreative() && !player.hasPermissionLevel(2)) {
                    player.sendMessage(Text.literal("No permission to apply skeletal pose"), true);
                    return;
                }
                BodyPartManager.applySkeletalPose(player, packet.poseValues(), packet.bendValues(), packet.radius());
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(UpdateBodyPoseDefaultsC2SPacket.ID, (packet, context) -> {
            context.server().execute(() -> {
                ServerPlayerEntity player = context.player();
                if (!player.isCreative() && !player.hasPermissionLevel(2)) {
                    player.sendMessage(Text.literal("No permission to update body pose defaults"), true);
                    return;
                }
                BodyPoseDefaultsConfig.update(packet.slimModel(), packet.poseMode());
                player.sendMessage(Text.literal("Body pose defaults saved on server"), true);
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(UpdatePlacedBodyPoseC2SPacket.ID, (packet, context) -> {
            context.server().execute(() -> {
                ServerPlayerEntity player = context.player();
                if (!player.isCreative() && !player.hasPermissionLevel(2)) {
                    player.sendMessage(Text.literal("No permission to update placed body pose"), true);
                    return;
                }
                BodyPartManager.updatePlacedCombinedDisplayPose(player, packet.entityId(), packet.poseMode(),
                        packet.poseValues(), packet.bendValues(), packet.bones(),
                        packet.offsetX(), packet.offsetY(), packet.offsetZ(),
                        packet.rotationPitch(), packet.rotationYaw(), packet.rotationRoll(), packet.modelScale(),
                        packet.liveUpdate());
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(ThroughConfigUpdateC2SPacket.ID, (packet, context) -> {
            context.server().execute(() -> {
                if (!context.player().hasPermissionLevel(2) && !context.player().isCreative()) {
                    context.player().sendMessage(Text.literal("§c你没有权限修改穿墙配置"), true);
                    return;
                }
                ThroughConfig newConfig = ThroughConfig.fromJson(packet.json());
                ThroughConfig.setInstance(newConfig);
                for (ServerPlayerEntity p : context.server().getPlayerManager().getPlayerList()) {
                    ServerPlayNetworking.send(p, new ThroughConfigS2CPacket(newConfig.toJson()));
                }
                context.player().sendMessage(Text.literal("§a穿墙配置已更新"), true);
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(RequestImitateConfigC2SPacket.ID, (packet, context) -> {
            ServerPlayNetworking.send(context.player(), new ImitateConfigS2CPacket(ImitateConfig.getInstance().toJson()));
        });

        ServerPlayNetworking.registerGlobalReceiver(UpdateImitateConfigC2SPacket.ID, (packet, context) -> {
            context.server().execute(() -> {
                if (!context.player().hasPermissionLevel(2) && !context.player().isCreative()) {
                    context.player().sendMessage(Text.literal("§c你没有权限修改模仿配置"), true);
                    return;
                }
                ImitateConfig newConfig = ImitateConfig.fromJson(packet.json());
                ImitateConfig.setInstance(newConfig);
                for (ServerPlayerEntity p : context.server().getPlayerManager().getPlayerList()) {
                    ServerPlayNetworking.send(p, new ImitateConfigS2CPacket(newConfig.toJson()));
                }
                context.player().sendMessage(Text.literal("§a模仿配置已更新并同步"), true);
            });
        });

        // ----- 窃密配置包接收器 -----
        ServerPlayNetworking.registerGlobalReceiver(SecretPackets.RequestConfigC2S.ID, (packet, context) -> {
            SecretConfig config = SecretConfig.getInstance();
            ServerPlayNetworking.send(context.player(), new SecretPackets.ConfigS2C(config.toJson()));
        });

        ServerPlayNetworking.registerGlobalReceiver(SecretPackets.UpdateConfigC2S.ID, (packet, context) -> {
            context.server().execute(() -> {
                SecretConfig newConfig = SecretConfig.fromJson(packet.json());
                SecretConfig.setInstance(newConfig);
                // 同步 mindreading 命令（范围/概率）
                for (int stage = 1; stage <= newConfig.stages.length; stage++) {
                    int range = newConfig.stages[stage-1].range;
                    double probability = newConfig.stages[stage-1].probability;
                    String command = "mindreading " + stage + " " + range + " " + probability;
                    context.server().getCommandManager().executeWithPrefix(context.server().getCommandSource().withLevel(4), command);
                }
                for (ServerPlayerEntity p : context.server().getPlayerManager().getPlayerList()) {
                    ServerPlayNetworking.send(p, new SecretPackets.ConfigS2C(newConfig.toJson()));
                }
                context.player().sendMessage(Text.literal("§a窃密配置已更新，并已同步 mindreading 范围/概率"), true);
            });
        });

        // ===== 3. 命令注册 =====
        ServerPlayNetworking.registerGlobalReceiver(FloatingPackets.RequestConfigC2S.ID, (packet, context) ->
                ServerPlayNetworking.send(context.player(), new FloatingPackets.ConfigS2C(FloatingConfig.getInstance().toJson())));

        ServerPlayNetworking.registerGlobalReceiver(FloatingPackets.UpdateConfigC2S.ID, (packet, context) -> {
            context.server().execute(() -> {
                ServerPlayerEntity player = context.player();
                if (!player.hasPermissionLevel(2) && !player.isCreative()) {
                    player.sendMessage(Text.literal("\u00a7cNo permission to update floating config"), true);
                    return;
                }
                FloatingConfig newConfig = FloatingConfig.fromJson(packet.json());
                FloatingConfig.setInstance(newConfig);
                for (ServerPlayerEntity p : context.server().getPlayerManager().getPlayerList()) {
                    ServerPlayNetworking.send(p, new FloatingPackets.ConfigS2C(newConfig.toJson()));
                }
                player.sendMessage(Text.literal("\u00a7aFloating config updated"), true);
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(PlantMagicPackets.RequestConfigC2S.ID, (packet, context) ->
                ServerPlayNetworking.send(context.player(), new PlantMagicPackets.ConfigS2C(PlantMagicConfig.getInstance().toJson())));

        ServerPlayNetworking.registerGlobalReceiver(PlantMagicPackets.UpdateConfigC2S.ID, (packet, context) -> {
            context.server().execute(() -> {
                ServerPlayerEntity player = context.player();
                if (!player.hasPermissionLevel(2) && !player.isCreative()) {
                    player.sendMessage(Text.literal("\u00a7cNo permission to update plant magic config"), true);
                    return;
                }
                PlantMagicConfig newConfig = PlantMagicConfig.fromJson(packet.json());
                PlantMagicConfig.setInstance(newConfig);
                for (ServerPlayerEntity p : context.server().getPlayerManager().getPlayerList()) {
                    ServerPlayNetworking.send(p, new PlantMagicPackets.ConfigS2C(newConfig.toJson()));
                }
                player.sendMessage(Text.literal("\u00a7aPlant magic config updated"), true);
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(FloatingPackets.ToggleC2S.ID, (packet, context) -> {
            context.server().execute(() -> {
                ServerPlayerEntity player = context.player();
                com.kuilunfuzhe.monvhua.features.floating.floating.applyServerFloating(player, packet.active());
                ServerPlayNetworking.send(player, new FloatingEnergySyncS2CPacket(
                        com.kuilunfuzhe.monvhua.features.floating.floating.getEnergy(player),
                        com.kuilunfuzhe.monvhua.features.floating.floating.getMaxEnergy(),
                        player.getCommandTags().contains("Floating"),
                        com.kuilunfuzhe.monvhua.features.floating.floating.isFloatingServer(player.getUuid())
                ));
            });
        });

        CommandRegistrationCallback.EVENT.register(GiveBodyPartCommand::register);
        CommandRegistrationCallback.EVENT.register(ReplaceBodyPartCommand::register);
        CommandRegistrationCallback.EVENT.register(WatchCommand::register);
        CommandRegistrationCallback.EVENT.register(MirrorCommand::register);
        CommandRegistrationCallback.EVENT.register(ClairvoyanceCommand::register);
        CommandRegistrationCallback.EVENT.register(ActionCommand::register);
        CommandRegistrationCallback.EVENT.register(SkeletalBodyPartCommand::register);
        CommandRegistrationCallback.EVENT.register(GravityCommand::register);
        CommandRegistrationCallback.EVENT.register(SwingCommand::register);
        CommandRegistrationCallback.EVENT.register(PaintGraffitiCommand::register);
        CommandRegistrationCallback.EVENT.register(HotBackpackSaveFeature::registerCommands);
        CommandRegistrationCallback.EVENT.register(PlayerListRestrictCommand::register);

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(CommandManager.literal("clairvoyance-body-merge_肢体合并")
                    .requires(source -> source.hasPermissionLevel(2))
                    .executes(context -> {
                        ServerPlayerEntity player = context.getSource().getPlayer();
                        if (player == null) return 0;
                        return BodyPartManager.mergeBodyParts(player);
                    })
            );
            dispatcher.register(CommandManager.literal("clairvoyance-body-clear-inventory-entities_清除背包实体")
                    .requires(source -> source.hasPermissionLevel(2))
                    .executes(context -> clearBodyBackpackInteractions(context.getSource(), 4.0D))
                    .then(CommandManager.argument("radius_半径", DoubleArgumentType.doubleArg(0.5D, 64.0D))
                            .executes(context -> clearBodyBackpackInteractions(context.getSource(), DoubleArgumentType.getDouble(context, "radius_半径")))
                    )
            );
        });

        // ===== 4. 配置系统 =====
        GlobalConfigManager configManager = new GlobalConfigManager();
        ActionConfig actionConfig = ActionConfig.getInstance();
        ActionEngine.initialize(actionConfig);
        TimelineScheduler.initialize(actionConfig);
        ServerTickEvents.END_SERVER_TICK.register(TimelineScheduler::tick);

        ServerPlayNetworking.registerGlobalReceiver(RequestGlobalConfigC2S.ID, (packet, context) -> {
            sendGlobalConfigToPlayer(context.player(), configManager);
        });

        ServerPlayNetworking.registerGlobalReceiver(RequestConfigC2SPacket.ID, (packet, context) -> {
            ServerPlayerEntity player = context.player();
            ServerPlayNetworking.send(player, new SyncConfigS2CPacket(GazeConfig.getInstance().toJson()));
        });

        ServerPlayNetworking.registerGlobalReceiver(UpdateGlobalConfigC2S.ID, (packet, context) -> {
            if (context.player().hasPermissionLevel(2)) {
                configManager.updateStageConfig(packet.stage(), packet.dailyLimit(), packet.maxMarks(),
                        packet.minScore(), packet.maxScore(), packet.markExpireSeconds(), packet.parrotDailyLimit(),
                        packet.uiDrainRate(), packet.watchDrainRate(), packet.regenRate()
                );
                for (ServerPlayerEntity player : context.player().getServer().getPlayerManager().getPlayerList()) {
                    sendGlobalConfigToPlayer(player, configManager);
                    player.sendMessage(Text.literal("§e[千里眼] 阶段 " + packet.stage() + " 配置已更新"), false);
                }
                context.player().sendMessage(Text.literal("§a阶段 " + packet.stage() + " 配置已更新并同步"), true);
            } else {
                context.player().sendMessage(Text.literal("§c我做不到"), true);
            }
        });

        registerActionEditorReceivers();

        // ===== 5. 玩家加入时同步 =====
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity player = handler.getPlayer();
            sendGlobalConfigToPlayer(player, configManager);
            int stage = Evil_Eyes.getPlayerStage(player, configManager);
            ServerPlayNetworking.send(player, new PlayerStageS2C(stage));
            MirrorCommand.syncToClient(player);
            ServerPlayNetworking.send(player, new ThroughConfigS2CPacket(ThroughConfig.getInstance().toJson()));
            ServerPlayNetworking.send(player, new FloatingPackets.ConfigS2C(FloatingConfig.getInstance().toJson()));
            ServerPlayNetworking.send(player, new PlantMagicPackets.ConfigS2C(PlantMagicConfig.getInstance().toJson()));
            ServerPlayNetworking.send(player, new PaintOverlayPackets.PaintConfigS2C(PaintConfig.getInstance().toJson()));
            GravityMagic.syncConfigTo(player);
            GravityMagic.syncAreaGravityTo(player);
            PaintBucketBlock.syncAllCarriedBucketsTo(player);

            // 同步漂浮魔法标签（完全魔女化 + Floating）
            ServerPlayNetworking.send(player, new FullWitchTagSyncS2CPacket(
                    player.getCommandTags().contains("MonvhuaFull"),
                    com.kuilunfuzhe.monvhua.features.floating.floating.hasFullWitchFlight(player),
                    player.getCommandTags().contains("Floating")
            ));

            // 同步玩家列表限制状态
            if (PlayerListRestrictConfig.getInstance().isEnabled()) {
                ServerPlayNetworking.send(player, new PlayerListRestrictS2CPacket(true));
            }
        });

        // ===== 6. 持久化加载 =====
        MirrorDataStore.load();

        // ===== 7. 摄像机追踪 & 镜面视口 tick =====
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            CameraWatchManager.tick(server);
            ImitateManager.tick(server);
            SilenceServerManager.tick(server);
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                MirrorCommand.tickViewports(player);
                MirrorCommand.tickCharging(player);
            }
        });

        ServerPlayNetworking.registerGlobalReceiver(CameraWatchStartC2SPacket.ID, (packet, context) -> {
            ServerPlayerEntity player = context.player();
            CameraWatchManager.startWatching(player, packet.targetUuid(), player.getServer());
        });

        ServerPlayNetworking.registerGlobalReceiver(CameraWatchStopC2SPacket.ID, (packet, context) -> {
            ServerPlayerEntity player = context.player();
            MinecraftServer server = player.getServer();
            CameraWatchManager.stopWatching(player, server);
            Evil_Eyes.forceStopWatching(player, server);
        });

        // ===== 8. 模块初始化 =====
        Evil_Eyes.initialize(configManager);
        com.kuilunfuzhe.monvhua.features.floating.floating.initialize(configManager);
        Gazeguidance.initialize();
        ModItems.initialize();
        ChestLinkItems.initialize();
        CommandPanelItems.initialize();
        GravityItems.initialize();
        GravityMagic.initialize();
        AreaTipItems.initialize();
        AreaTipFeature.initialize();
        PlantMagicItems.initialize();
        SwingAssemblyItems.initialize();
        SwingAssembly.initialize();
        PlantMagic.initialize(configManager);
        BlockHoleItems.initialize();
        PortalItems.initialize();
        PaintItems.initialize();
        com.kuilunfuzhe.monvhua.features.forensics.cards.ClueCardService.initialize();
        PaintOverlayFeature.initialize();
        DissolveFeature.initializeServer();
        com.kuilunfuzhe.monvhua.features.glitch.GlitchPlaneServerController.initialize();
        com.kuilunfuzhe.monvhua.features.glitch.playerglitch.PlayerGlitchServerController.initialize();
        InjuredBleedingFeature.initialize();
        HotBackpackSaveFeature.initialize();
        PlayerBindingFeature.initialize();
        UiActivityServer.initialize();
        ThroughItem.initialize(configManager);
        PossessionFeature.initialize();
        ModBlocks.initialize();
        Assembly_ModItems.initialize();
        mirror_of_then_and_now.initialize();
        ModBlockEntities.initialize();
        ModEntities.initialize();
        ModScreenHandlers.initialize();
        ModItemGroups.initialize();
        ImitateItem.initialize();
        ImitateManager.initialize();
        ModSounds.initialize();
        SoundWavePacket.registerHandler();
        ServerPlayNetworking.registerGlobalReceiver(SilencePacket.ID, (packet, context) -> {
            context.server().execute(() -> {
                SilenceEffect.execute(context.player(), packet.targetUUID());
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(RequestSilenceTargetsC2SPacket.ID, (packet, context) -> {
            context.server().execute(() -> {
                ServerPlayerEntity caster = context.player();
                double radius = Math.max(0.0D, packet.radius());
                List<SilenceTargetsS2CPacket.Entry> entries = new ArrayList<>();
                for (ServerPlayerEntity target : context.server().getPlayerManager().getPlayerList()) {
                    if (target.getUuid().equals(caster.getUuid())) {
                        continue;
                    }
                    double distance = caster.distanceTo(target);
                    if (distance > radius) {
                        continue;
                    }
                    entries.add(new SilenceTargetsS2CPacket.Entry(
                            target.getUuid(),
                            target.getGameProfile().getName(),
                            tag_pitch.tagForEntity(target),
                            distance
                    ));
                }
                entries.sort(Comparator
                        .comparingDouble(SilenceTargetsS2CPacket.Entry::distance)
                        .thenComparing(entry -> tag_pitch.replaceTags(entry.name())));
                ServerPlayNetworking.send(caster, new SilenceTargetsS2CPacket(radius, entries));
            });
        });


        // ===== 9. 功能事件注册 =====
        CarryEvents.register();
        ViewingModeBlocker.register();
        com.kuilunfuzhe.monvhua.features.forensics.Forensics.initialize();
        BodyPartManager.registerEvents();

        // ===== 10. 打开他人背包 =====
        ServerPlayNetworking.registerGlobalReceiver(OpenOtherInventoryPayload.ID, (payload, context) -> {
            ServerPlayerEntity requester = context.player();
            if (!requester.isCreative()) {
                if (!requester.getCommandTags().contains("kaibao")) {
                    requester.sendMessage(Text.literal("§c你没有§k12§r打开§k1234§r"), false);
                    return;
                }
            }
            ServerWorld world = (ServerWorld) requester.getWorld();
            Entity target = world.getEntityById(payload.targetEntityId());
            if (!(target instanceof ServerPlayerEntity targetPlayer)) {
                requester.sendMessage(Text.literal("§c目标玩家不存在"), false);
                return;
            }
            if (requester.distanceTo(targetPlayer) > 3.0) {
                requester.sendMessage(Text.literal("§c太远了，也许我该离近点？"), false);
                return;
            }
            if (targetPlayer.isDead() || !targetPlayer.isAlive()) {
                requester.sendMessage(Text.literal("§c目标玩家已死亡"), false);
                return;
            }
            VIEWING_MAP.put(requester, targetPlayer);
            requester.openHandledScreen(new OtherPlayerInventoryScreenHandlerFactory(targetPlayer));
        });

        Registry.register(Registries.SCREEN_HANDLER, Identifier.of(MOD_ID, "other_inventory"), OTHER_INVENTORY_HANDLER);

        // ===== 11. 锚点破坏 =====
        ServerPlayNetworking.registerGlobalReceiver(AnchorDestroyC2S.ID, (packet, context) -> {
            ServerPlayerEntity player = context.player();
            UUID standId = packet.standId();
            World world = player.getWorld();
            Entity stand = world.getEntity(standId);
            UUID ownerUuid = Evil_Eyes.armorStandOwner.get(standId);
            if (ownerUuid == null || !ownerUuid.equals(player.getUuid())) {
                player.sendMessage(Text.literal("\u00a7cAnchor is not yours"), true);
                Evil_Eyes.syncAnchorListToClient(player);
                return;
            }
            if (!(stand instanceof ArmorStandEntity)) {
                Evil_Eyes.armorStandOwner.remove(standId);
                Evil_Eyes.armorStandSpawnTick.remove(standId);
                Evil_Eyes.configManager.removeActiveParrot(ownerUuid);
                Evil_Eyes.syncAnchorListToClient(player);
                player.sendMessage(Text.literal("§c锚点不存在"), true);
                return;
            }
            if (stand instanceof ArmorStandEntity armorStand) {
                Evil_Eyes.sendExplosionToNearbyPlayers(stand, player.getServer());
                stand.remove(Entity.RemovalReason.DISCARDED);
                Evil_Eyes.armorStandOwner.remove(standId);
                Evil_Eyes.armorStandSpawnTick.remove(standId);
                if (ownerUuid != null) {
                    Evil_Eyes.configManager.removeActiveParrot(ownerUuid);
                }
                Evil_Eyes.syncAnchorListToClient(player);
                player.sendMessage(Text.literal("§a锚点已破坏"), true);
            } else {
                player.sendMessage(Text.literal("§c锚点不存在"), true);
            }
        });

        // ===== 12. 魔女化效果 tick 循环 =====
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            tickCounter++;
            if (tickCounter < 20) return;
            tickCounter = 0;

            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                UUID uuid = player.getUuid();
                WitchRole role = WitchRole.fromPlayer(player);

                // 先处理待发送的腐化消息
                processPendingTainted(player, uuid);

                if (role == null) {
                    RegistryEntry<StatusEffect> prev = lastEffect.remove(uuid);
                    if (prev != null) player.removeStatusEffect(prev);
                    cancelPendingTainted(uuid);
                    continue;
                }

                Scoreboard scoreboard = player.getScoreboard();
                ScoreboardObjective objective = scoreboard.getNullableObjective(OBJECTIVE_NAME);
                if (objective == null) continue;

                var info = scoreboard.getScore(player, objective);
                int value = info == null ? 0 : info.getScore();
                WitchStage stage = WitchStage.fromScore(value);
                if (stage == WitchStage.PROTO_WITCH
                        && player.getCommandTags().contains("MonvhuaFull")) {
                    stage = WitchStage.WITCH;
                }
                RegistryEntry<StatusEffect> desired = EFFECTS.get(role).get(stage);

                RegistryEntry<StatusEffect> previous = lastEffect.get(uuid);
                if (previous == desired) continue;

                // 阶段/角色变化：取消所有待发送的腐化消息
                cancelPendingTainted(uuid);
                lastEffect.put(uuid, desired);
                if (previous != null) player.removeStatusEffect(previous);
                player.addStatusEffect(new StatusEffectInstance(
                        desired,
                        -1, // 无限持续时间
                        0, false, false, true
                ));

                // 聊天消息
                String fullName = "魔女化阶段——" + stage.displayName;
                if (previous != null) {
                    player.sendMessage(
                            Text.literal("【阶段变化】").formatted(Formatting.GRAY)
                                    .append(Text.literal(fullName).formatted(stage.chatColor))
                    );
                    ImitateManager.resetCooldowns(uuid);
                    ServerPlayNetworking.send(player, new ResetCooldownsS2CPacket());
                }
                player.sendMessage(
                        Text.literal("◆ " + fullName).formatted(stage.chatColor, Formatting.BOLD)
                );

                // 阶段描述
                if (stage == WitchStage.TAINTED) {
                    List<String> variants = new ArrayList<>(role.taintedVariants);
                    Collections.shuffle(variants, RANDOM);
                    String description = variants.get(0);
                    player.sendMessage(
                            Text.literal(description).formatted(Formatting.GRAY)
                    );
                    if (variants.size() >= 3) {
                        pendingTainted.put(uuid, new ArrayList<>(variants.subList(1, 3)));
                        pendingTaintedDelay.put(uuid, 90 + RANDOM.nextInt(61));
                    }
                } else {
                    String description = role.getDialogue(stage);
                    Formatting descColor = stage.threshold >= 60 ? Formatting.DARK_RED : Formatting.GRAY;
                    player.sendMessage(
                            Text.literal(description).formatted(descColor)
                    );
                }
            }
        });

        // ===== 13. 断线清理 =====
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayerEntity player = handler.getPlayer();
            UUID uuid = player.getUuid();
            lastEffect.remove(uuid);
            cancelPendingTainted(uuid);
            floatingPlayers.remove(uuid);
            floatingPlayersServer.remove(uuid);
            CameraWatchManager.stopWatching(player, server);
            Evil_Eyes.forceStopWatching(player, server);
            Evil_Eyes.clearPlayerMarks(uuid);
            VIEWING_MAP.remove(player);
            VIEWING_MAP.values().removeIf(v -> v == player);
            VIEW_MODE_PREFERENCE.remove(uuid);
            VIEW_LOGIC_PREFERENCE.remove(uuid);
            MirrorCommand.cleanup(uuid);
            TimelineScheduler.cleanupPlayer(uuid);
            ThroughItem.exitSecrecy(player);
            PaintBucketBlock.dropCarried(player);
        });

        // ===== 14. 死亡清理 =====
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayerEntity player) {
                UUID uuid = player.getUuid();
                lastEffect.remove(uuid);
                cancelPendingTainted(uuid);
                floatingPlayers.remove(uuid);
                floatingPlayersServer.remove(uuid);
                MirrorCommand.cleanup(uuid);
                ThroughItem.exitSecrecy(player);
                PaintBucketBlock.dropCarried(player);
            }
        });

        // ===== 15. 漂浮/缓降玩家免疫摔落伤害 =====
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayerEntity player) {
                PaintBucketBlock.handleDamage(player);
            }
            if (entity instanceof ServerPlayerEntity player
                    && source.isOf(DamageTypes.IN_WALL)
                    && ThroughItem.isPhaseNoClip(player)) {
                return false;
            }
            if (entity instanceof ServerPlayerEntity player
                    && source.isOf(DamageTypes.FALL)
                    && (floatingPlayers.contains(player.getUuid())
                    || com.kuilunfuzhe.monvhua.features.floating.floating.shouldPreventFallDamage(player))) {
                player.fallDistance = 0;
                return false;
            }
            if (entity instanceof net.minecraft.entity.LivingEntity living) {
                InjuredBleedingFeature.handleDamage(living, amount);
            }
            return true;
        });
        // 注册漂浮魔法能量系统
        ServerTickHandler.register();
        // ===== 幻想系统初始化 =====
        FantasyManager.initialize();
    }

    private static int clearBodyBackpackInteractions(net.minecraft.server.command.ServerCommandSource source, double radius) {
        ServerPlayerEntity player;
        try {
            player = source.getPlayerOrThrow();
        } catch (Exception e) {
            source.sendError(Text.literal("此命令只能由玩家执行"));
            return 0;
        }
        int count = BodyPartManager.clearNearbyBackpackInteractions(player, radius);
        source.sendFeedback(() -> Text.literal("已清除附近 " + count + " 个躯干背包交互实体"), true);
        return count;
    }

    private static void registerActionEditorReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(RequestActionsConfigC2S.ID, (packet, context) ->
                context.server().execute(() -> sendActionsConfig(context.player())));

        ServerPlayNetworking.registerGlobalReceiver(UpdateActionsConfigC2S.ID, (packet, context) ->
                context.server().execute(() -> {
                    ServerPlayerEntity player = context.player();
                    if (!canEditActions(player)) return;
                    try {
                        ActionConfig.setInstance(ActionConfig.fromJson(packet.json()));
                        ActionEngine.reloadConfig();
                        TimelineScheduler.reloadConfig();
                        sendActionsConfig(player);
                    } catch (Exception e) {
                        player.sendMessage(Text.literal("Invalid action config json"), true);
                    }
                }));

        ServerPlayNetworking.registerGlobalReceiver(PreviewActionC2S.ID, (packet, context) ->
                context.server().execute(() -> {
                    try {
                        ActionConfig.ActionDef def = ActionConfig.actionDefFromJson(packet.actionJson());
                        String text = ActionExecutor.executePreviewText(def, context.player());
                        String id = def != null && def.id != null ? def.id : "";
                        ServerPlayNetworking.send(context.player(), new PreviewResultS2C(id, text));
                    } catch (Exception e) {
                        ServerPlayNetworking.send(context.player(), new PreviewResultS2C("", "Preview failed: " + e.getMessage()));
                    }
                }));

        ServerPlayNetworking.registerGlobalReceiver(PreviewTimelineC2S.ID, (packet, context) ->
                context.server().execute(() -> {
                    ActionConfig cfg = ActionConfig.getInstance();
                    List<PreviewTimelineResultS2C.PreviewEntry> entries = new ArrayList<>();
                    List<Integer> seconds = new ArrayList<>(cfg.timelineSchedule.keySet());
                    Collections.sort(seconds);
                    for (int second : seconds) {
                        List<String> ids = cfg.timelineSchedule.get(second);
                        if (ids == null) continue;
                        for (String actionId : ids) {
                            if (actionId == null || actionId.isBlank()) continue;
                            cfg.findById(actionId).ifPresent(def -> entries.add(
                                    new PreviewTimelineResultS2C.PreviewEntry(second, actionId,
                                            ActionExecutor.executePreviewText(def, context.player()), def.actionType)));
                        }
                    }
                    if (entries.isEmpty()) {
                        entries.add(new PreviewTimelineResultS2C.PreviewEntry(0, "timeline",
                                "No timeline actions. Add actions to the timeline first, or check action ids.", "INFO"));
                    }
                    ServerPlayNetworking.send(context.player(), new PreviewTimelineResultS2C(entries));
                }));

        ServerPlayNetworking.registerGlobalReceiver(TimelineControlC2S.ID, (packet, context) ->
                context.server().execute(() -> {
                    ServerPlayerEntity player = context.player();
                    String action = packet.action() == null ? "" : packet.action().toUpperCase(Locale.ROOT);
                    boolean changedSchedule = false;
                    switch (action) {
                        case "START" -> TimelineScheduler.start(player);
                        case "STOP" -> TimelineScheduler.stop(player);
                        case "PAUSE" -> TimelineScheduler.pause(player);
                        case "RESUME" -> TimelineScheduler.resume(player);
                        case "SET_LOOP" -> TimelineScheduler.setLoop(player, true);
                        case "SET_LOOP_OFF" -> TimelineScheduler.setLoop(player, false);
                        case "JUMP", "SEEK" -> TimelineScheduler.jumpTo(player, packet.second());
                        case "ADD" -> {
                            if (!canEditActions(player)) return;
                            if (packet.actionId() == null || packet.actionId().isBlank()) {
                                createEmptyTimelineSecond(packet.second());
                            } else {
                                TimelineScheduler.addAction(player, Math.max(0, packet.second()), packet.actionId());
                            }
                            changedSchedule = true;
                        }
                        case "REMOVE" -> {
                            if (!canEditActions(player)) return;
                            TimelineScheduler.removeAction(player, packet.second(), packet.actionId());
                            changedSchedule = true;
                        }
                        case "MOVE_UP" -> {
                            if (!canEditActions(player)) return;
                            TimelineScheduler.moveUp(player, packet.second(), packet.actionId());
                            changedSchedule = true;
                        }
                        case "MOVE_DOWN" -> {
                            if (!canEditActions(player)) return;
                            TimelineScheduler.moveDown(player, packet.second(), packet.actionId());
                            changedSchedule = true;
                        }
                        case "REMOVE_SECOND" -> {
                            if (!canEditActions(player)) return;
                            TimelineScheduler.removeSecond(player, packet.second());
                            changedSchedule = true;
                        }
                    }
                    if (changedSchedule) sendActionsConfig(player);
                }));

        ServerPlayNetworking.registerGlobalReceiver(ListActionFilesC2S.ID, (packet, context) ->
                context.server().execute(() ->
                        ServerPlayNetworking.send(context.player(), new ActionFilesListS2C(listActionFiles()))));

        ServerPlayNetworking.registerGlobalReceiver(LoadActionFileC2S.ID, (packet, context) ->
                context.server().execute(() -> {
                    ServerPlayerEntity player = context.player();
                    if (!canEditActions(player)) return;
                    Path path = resolveActionFile(packet.filename());
                    if (path == null || !Files.isRegularFile(path)) {
                        player.sendMessage(Text.literal("Action file not found: " + packet.filename()), true);
                        return;
                    }
                    try {
                        ActionConfig.setInstance(ActionConfig.fromJson(Files.readString(path)));
                        ActionEngine.reloadConfig();
                        TimelineScheduler.reloadConfig();
                        sendActionsConfig(player);
                    } catch (IOException e) {
                        player.sendMessage(Text.literal("Failed to load action file: " + e.getMessage()), true);
                    }
                }));
    }

    private static boolean canEditActions(ServerPlayerEntity player) {
        return player != null && (player.hasPermissionLevel(2) || player.isCreative());
    }

    private static void sendActionsConfig(ServerPlayerEntity player) {
        ActionConfig cfg = ActionConfig.getInstance();
        ServerPlayNetworking.send(player, new ActionsConfigS2C(cfg.toJson()));
        TimelineScheduler.PlayerTimelineState state = TimelineScheduler.getOrCreate(player);
        ServerPlayNetworking.send(player, new TimelineStateS2C(
                state.currentTick / 20, state.running, state.paused, state.loop, TimelineScheduler.getMaxSecond()));
    }

    private static void createEmptyTimelineSecond(int second) {
        ActionConfig cfg = ActionConfig.getInstance();
        cfg.timelineSchedule.computeIfAbsent(Math.max(0, second), k -> new ArrayList<>());
        cfg.save();
        ActionEngine.reloadConfig();
        TimelineScheduler.reloadConfig();
    }

    private static List<String> listActionFiles() {
        Path base = FabricLoader.getInstance().getConfigDir().resolve("monvhua").normalize();
        List<String> files = new ArrayList<>();
        if (Files.isRegularFile(base.resolve("actions.json"))) files.add("actions.json");
        Path actionDir = base.resolve("actions");
        if (Files.isDirectory(actionDir)) {
            try (java.util.stream.Stream<Path> stream = Files.list(actionDir)) {
                stream.filter(Files::isRegularFile)
                        .filter(path -> path.getFileName().toString().endsWith(".json"))
                        .sorted()
                        .forEach(path -> files.add("actions/" + path.getFileName()));
            } catch (IOException ignored) {}
        }
        return files;
    }

    private static Path resolveActionFile(String filename) {
        if (filename == null || filename.isBlank()) return null;
        Path base = FabricLoader.getInstance().getConfigDir().resolve("monvhua").normalize();
        Path path = base.resolve(filename).normalize();
        if (!path.startsWith(base)) return null;
        return path;
    }

    private static void processPendingTainted(ServerPlayerEntity player, UUID uuid) {
        Integer delay = pendingTaintedDelay.get(uuid);
        if (delay == null) return;

        if (delay > 0) {
            pendingTaintedDelay.put(uuid, delay - 1);
            return;
        }

        List<String> queue = pendingTainted.get(uuid);
        if (queue != null && !queue.isEmpty()) {
            String msg = queue.remove(0);
            player.sendMessage(
                    Text.literal(msg).formatted(Formatting.GRAY)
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

    private static void sendGlobalConfigToPlayer(ServerPlayerEntity player, GlobalConfigManager configManager) {
        JsonObject root = new JsonObject();
        for (int i = 1; i <= 7; i++) {
            var cfg = configManager.getStageConfig(i);
            JsonObject stageObj = new JsonObject();
            stageObj.addProperty("dailyLimit", cfg.dailyLimit());
            stageObj.addProperty("maxMarks", cfg.maxMarks());
            stageObj.addProperty("minScore", cfg.minScore());
            stageObj.addProperty("maxScore", cfg.maxScore());
            stageObj.addProperty("watchRequiredTicks", cfg.watchRequiredTicks());
            stageObj.addProperty("markExpireSeconds", cfg.markExpireSeconds());
            stageObj.addProperty("parrotDailyLimit", cfg.parrotDailyLimit());
            stageObj.addProperty("maxActiveParrots", cfg.maxActiveParrots());
            stageObj.addProperty("uiDrainRate", cfg.uiDrainRate());
            stageObj.addProperty("watchDrainRate", cfg.watchDrainRate());
            stageObj.addProperty("regenRate", cfg.regenRate());
            root.add("stage" + i, stageObj);
        }
        String json = root.toString();
        ServerPlayNetworking.send(player, new GlobalConfigS2C(json));
    }
}
