package com.kuilunfuzhe.monvhua.features.imitate;

import com.kuilunfuzhe.monvhua.features.witchcraft.WitchStage;
import com.kuilunfuzhe.monvhua.event.tag_pitch;
import com.kuilunfuzhe.monvhua.item.config.ImitateConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;

import static com.kuilunfuzhe.monvhua.features.evil_eyes.Evil_Eyes.configManager;

public class ImitateManager {

    private static final Logger LOGGER = LoggerFactory.getLogger("monvhua-imitate");

    private static final Map<UUID, String> imitateMap = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> imitateEndTime = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> switchCooldownEnd = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> soundWaveCooldownEnd = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> silenceCooldownEnd = new ConcurrentHashMap<>();
    private static final Map<UUID, Boolean> notifiedImitateEnd = new ConcurrentHashMap<>();
    private static final Map<UUID, AreaInfo> areaImitateMap = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> areaImitateEndTime = new ConcurrentHashMap<>();
    private static final Map<UUID, PendingAreaChat> areaImitateSupplementalChats = new ConcurrentHashMap<>();

    public static class AreaInfo {
        public final String roleName;
        public final double centerX;
        public final double centerY;
        public final double centerZ;
        public final double radius;
        public final ResourceKey<Level> worldKey;

        public AreaInfo(String roleName, double centerX, double centerY, double centerZ, double radius, ResourceKey<Level> worldKey) {
            this.roleName = roleName;
            this.centerX = centerX;
            this.centerY = centerY;
            this.centerZ = centerZ;
            this.radius = radius;
            this.worldKey = worldKey;
        }
    }

    private record PendingAreaChat(String message, long expiresAt) {
    }

    public static final String[] ROLES = {
            "樱羽艾玛",
            "二阶堂希罗",
            "泽渡可可",
            "橘雪莉",
            "远野汉娜",
            "夏目安安",
            "城崎诺亚",
            "莲见蕾雅",
            "佐伯米利亚",
            "黑部奈叶香",
            "宝生玛格",
            "紫藤亚里沙",
            "冰上梅露露",
            "典狱长",
            "月代雪"
    };

    public static WitchStage getWitchStage(ServerPlayer player) {
        Scoreboard scoreboard = player.getScoreboard();
        Objective objective = scoreboard.getObjective("monvhua");
        if (objective == null) {
            return WitchStage.SANE;
        }
        var info = scoreboard.getPlayerScoreInfo(player, objective);
        int value = info == null ? 0 : info.value();
        return WitchStage.fromScore(value);
    }

    public static int getWitchScore(ServerPlayer player) {
        Scoreboard scoreboard = player.getScoreboard();
        Objective objective = scoreboard.getObjective("monvhua");
        if (objective == null) {
            return 0;
        }
        var info = scoreboard.getPlayerScoreInfo(player, objective);
        return info == null ? 0 : info.value();
    }

    /**
     * 获取玩家的阶段值（1-8），用于查询对应阶段的配置参数。
     * @return 阶段值，若配置管理器未初始化则默认返回1
     */
    public static int getPlayerStage(ServerPlayer player) {
        if (configManager == null) return 1;
        return com.kuilunfuzhe.monvhua.features.evil_eyes.Evil_Eyes.getPlayerStage(player, configManager);
    }

    public static void setImitate(ServerPlayer player, String roleName) {
        if (isInSwitchCooldown(player)) {
            player.displayClientMessage(Component.literal("§c模仿冷却中，请等待").append(Component.literal(String.valueOf(getSwitchCooldownRemaining(player))).withStyle(ChatFormatting.RED)).append(Component.literal("秒")), true);
            return;
        }

        imitateMap.put(player.getUUID(), roleName);

        int stage = getPlayerStage(player);
        ImitateConfig config = ImitateConfig.getInstance();
        int duration = config.getDuration(stage);
        int cooldown = config.getSwitchCooldown(stage);

        LOGGER.info("设置模仿: 玩家={}, 角色={}, 阶段={}, 持续时间={}, 切换冷却={}", 
            player.getName().getString(), roleName, stage, duration, cooldown);

        if (duration > 0) {
            long endTime = System.currentTimeMillis() + duration * 1000L;
            imitateEndTime.put(player.getUUID(), endTime);
        }

        if (cooldown > 0) {
            long cooldownEnd = System.currentTimeMillis() + cooldown * 1000L;
            switchCooldownEnd.put(player.getUUID(), cooldownEnd);
        }

        player.displayClientMessage(Component.literal("§a开始模仿 ").append(getColoredRoleName(roleName)), true);
        player.displayClientMessage(Component.literal("§a你已开始模仿 ").append(getColoredRoleName(roleName)).append(Component.literal("§a，持续时间: ").append(Component.literal(duration > 0 ? duration + "秒" : "无限")).withStyle(ChatFormatting.GREEN)), false);
        notifiedImitateEnd.remove(player.getUUID());
    }

    public static void setAreaImitate(ServerPlayer player, String roleName, double centerX, double centerY, double centerZ, double radius) {
        if (isInSwitchCooldown(player)) {
            player.displayClientMessage(Component.literal("§c模仿冷却中，请等待").append(Component.literal(String.valueOf(getSwitchCooldownRemaining(player))).withStyle(ChatFormatting.RED)).append(Component.literal("秒")), true);
            return;
        }

        areaImitateMap.put(player.getUUID(), new AreaInfo(roleName, centerX, centerY, centerZ, radius, player.level().dimension()));

        int stage = getPlayerStage(player);
        ImitateConfig config = ImitateConfig.getInstance();
        int duration = config.getDuration(stage);
        int cooldown = config.getSwitchCooldown(stage);

        LOGGER.info("设置区域模仿: 玩家={}, 角色={}, 阶段={}, 持续时间={}, 切换冷却={}, 中心=({},{},{}), 范围={}", 
            player.getName().getString(), roleName, stage, duration, cooldown, centerX, centerY, centerZ, radius);

        if (duration > 0) {
            long endTime = System.currentTimeMillis() + duration * 1000L;
            areaImitateEndTime.put(player.getUUID(), endTime);
        } else {
            areaImitateEndTime.remove(player.getUUID());
        }

        if (cooldown > 0) {
            long cooldownEnd = System.currentTimeMillis() + cooldown * 1000L;
            switchCooldownEnd.put(player.getUUID(), cooldownEnd);
        }

        player.displayClientMessage(Component.literal("§a开始区域模仿 ").append(getColoredRoleName(roleName)), true);
        player.displayClientMessage(Component.literal("§a你已开始区域模仿 ").append(getColoredRoleName(roleName)).append(Component.literal("§a，范围: " + radius + "格")).withStyle(ChatFormatting.GREEN), false);
        notifiedImitateEnd.remove(player.getUUID());
    }

    public static void clearImitate(ServerPlayer player) {
        imitateMap.remove(player.getUUID());
        imitateEndTime.remove(player.getUUID());
        areaImitateMap.remove(player.getUUID());
        areaImitateEndTime.remove(player.getUUID());

        int stage = getPlayerStage(player);
        ImitateConfig config = ImitateConfig.getInstance();
        int cooldown = config.getSwitchCooldown(stage);

        if (cooldown > 0) {
            long cooldownEnd = System.currentTimeMillis() + cooldown * 1000L;
            switchCooldownEnd.put(player.getUUID(), cooldownEnd);
        }

        player.displayClientMessage(Component.literal("§a已取消模仿"), true);
    }

    public static AreaInfo getAreaInfo(ServerPlayer player) {
        return areaImitateMap.get(player.getUUID());
    }

    public static boolean hasAreaImitate(ServerPlayer player) {
        return areaImitateMap.containsKey(player.getUUID());
    }

    public static String getAreaImitateName(ServerPlayer player) {
        AreaInfo areaInfo = areaImitateMap.get(player.getUUID());
        return areaInfo == null ? null : areaInfo.roleName;
    }

    public static boolean isInAreaImitateArea(ServerPlayer recipient, ServerPlayer sender) {
        AreaInfo areaInfo = areaImitateMap.get(sender.getUUID());
        if (areaInfo == null) {
            return false;
        }
        if (areaInfo.worldKey != null && !recipient.level().dimension().equals(areaInfo.worldKey)) {
            return false;
        }

        double dx = recipient.getX() - areaInfo.centerX;
        double dy = recipient.getY() - areaInfo.centerY;
        double dz = recipient.getZ() - areaInfo.centerZ;
        return dx * dx + dy * dy + dz * dz <= areaInfo.radius * areaInfo.radius;
    }

    public static void markAreaImitateSupplementalChat(ServerPlayer recipient, String message) {
        if (recipient == null || message == null || message.isEmpty()) {
            return;
        }
        areaImitateSupplementalChats.put(recipient.getUUID(), new PendingAreaChat(message, System.currentTimeMillis() + 2000L));
    }

    public static boolean consumeAreaImitateSupplementalDuplicate(ServerPlayer recipient, Component content) {
        if (recipient == null || content == null) {
            return false;
        }

        PendingAreaChat pending = areaImitateSupplementalChats.get(recipient.getUUID());
        if (pending == null) {
            return false;
        }

        long now = System.currentTimeMillis();
        if (now > pending.expiresAt()) {
            areaImitateSupplementalChats.remove(recipient.getUUID(), pending);
            return false;
        }

        if (content.getString().contains(pending.message())) {
            areaImitateSupplementalChats.remove(recipient.getUUID(), pending);
            return true;
        }
        return false;
    }

    public static String getImitateName(ServerPlayer player) {
        return imitateMap.get(player.getUUID());
    }

    public static boolean isImitating(ServerPlayer player) {
        return imitateMap.containsKey(player.getUUID());
    }

    public static boolean hasPlayerTag(ServerPlayer player) {
        return player.getTags().contains("player");
    }

    public static boolean isInSwitchCooldown(ServerPlayer player) {
        Long endTime = switchCooldownEnd.get(player.getUUID());
        return endTime != null && System.currentTimeMillis() < endTime;
    }

    public static int getSwitchCooldownRemaining(ServerPlayer player) {
        Long endTime = switchCooldownEnd.get(player.getUUID());
        if (endTime == null) return 0;
        long remaining = (endTime - System.currentTimeMillis()) / 1000;
        return remaining > 0 ? (int) remaining : 0;
    }

    public static boolean canUseSoundWave(ServerPlayer player) {
        Long endTime = soundWaveCooldownEnd.get(player.getUUID());
        return endTime == null || System.currentTimeMillis() >= endTime;
    }

    public static void startSoundWaveCooldown(ServerPlayer player) {
        int stage = getPlayerStage(player);
        ImitateConfig config = ImitateConfig.getInstance();
        int cooldown = config.getSoundWaveCooldown(stage);

        LOGGER.info("设置声波震荡冷却: 玩家={}, 阶段={}, 冷却={}", 
            player.getName().getString(), stage, cooldown);

        if (cooldown > 0) {
            long cooldownEnd = System.currentTimeMillis() + cooldown * 1000L;
            soundWaveCooldownEnd.put(player.getUUID(), cooldownEnd);
        }
    }

    public static int getSoundWaveCooldownRemaining(ServerPlayer player) {
        Long endTime = soundWaveCooldownEnd.get(player.getUUID());
        if (endTime == null) return 0;
        long remaining = (endTime - System.currentTimeMillis()) / 1000;
        return remaining > 0 ? (int) remaining : 0;
    }

    public static long getImitateEndTime(UUID uuid) {
        return imitateEndTime.getOrDefault(uuid, 0L);
    }

    public static long getSwitchCooldownEndTime(UUID uuid) {
        return switchCooldownEnd.getOrDefault(uuid, 0L);
    }

    public static long getSoundWaveCooldownEndTime(UUID uuid) {
        return soundWaveCooldownEnd.getOrDefault(uuid, 0L);
    }

    public static void tick(net.minecraft.server.MinecraftServer server) {
        long now = System.currentTimeMillis();

        imitateEndTime.forEach((uuid, endTime) -> {
            if (now >= endTime) {
                ServerPlayer player = server.getPlayerList().getPlayer(uuid);
                if (player != null && !notifiedImitateEnd.containsKey(uuid)) {
                    player.displayClientMessage(Component.literal("§a模仿已结束").withStyle(ChatFormatting.GREEN), false);
                    notifiedImitateEnd.put(uuid, true);
                }
                imitateMap.remove(uuid);
                imitateEndTime.remove(uuid);
            }
        });

        areaImitateEndTime.forEach((uuid, endTime) -> {
            if (now >= endTime) {
                areaImitateMap.remove(uuid);
                areaImitateEndTime.remove(uuid);
            }
        });

        areaImitateSupplementalChats.forEach((uuid, pending) -> {
            if (now > pending.expiresAt()) {
                areaImitateSupplementalChats.remove(uuid, pending);
            }
        });
    }

    public static Component getColoredRoleName(String roleName) {
        return tag_pitch.coloredNameForName(roleName);
    }

    public static boolean canUseSilence(ServerPlayer player) {
        Long endTime = silenceCooldownEnd.get(player.getUUID());
        if (endTime == null) return true;
        return System.currentTimeMillis() >= endTime;
    }

    public static int getSilenceCooldownRemaining(ServerPlayer player) {
        Long endTime = silenceCooldownEnd.get(player.getUUID());
        if (endTime == null) return 0;
        long remaining = (endTime - System.currentTimeMillis()) / 1000;
        return remaining > 0 ? (int) remaining : 0;
    }

    public static void startSilenceCooldown(ServerPlayer player) {
        int stage = getPlayerStage(player);
        ImitateConfig config = ImitateConfig.getInstance();
        int cooldown = config.getSilenceCooldown(stage);

        LOGGER.info("设置静音冷却: 玩家={}, 阶段={}, 冷却={}", 
            player.getName().getString(), stage, cooldown);

        if (cooldown > 0) {
            long cooldownEnd = System.currentTimeMillis() + cooldown * 1000L;
            silenceCooldownEnd.put(player.getUUID(), cooldownEnd);
        }
    }

    public static long getSilenceCooldownEndTime(UUID uuid) {
        return silenceCooldownEnd.getOrDefault(uuid, 0L);
    }

    public static Component getFormattedName(ServerPlayer player) {
        String imitateName = getImitateName(player);
        if (imitateName != null) {
            return getColoredRoleName(imitateName);
        }
        return null;
    }

    public static void initialize() {
        LOGGER.info("ImitateManager initialized");
    }

    public static void resetCooldowns(UUID uuid) {
        switchCooldownEnd.remove(uuid);
        soundWaveCooldownEnd.remove(uuid);
        silenceCooldownEnd.remove(uuid);
        LOGGER.info("重置玩家冷却: {}", uuid);
    }
}
