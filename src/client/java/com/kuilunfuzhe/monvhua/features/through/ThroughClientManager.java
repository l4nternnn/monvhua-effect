package com.kuilunfuzhe.monvhua.features.through;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;


/**
 * 隐秘状态客户端管理器。
 * 进入隐秘状态时将非玩家音效音量降至10%，仅保留PLAYERS类音效（心跳声）不变，
 * 退出时通过EnumMap备份恢复原始音量设置。
 */
public final class ThroughClientManager {
    /** 配置默认值，客户端用它把速度配置换算成输入缩放比例。 */
    private static final double DEFAULT_PHASE_SPEED = 0.05D;
    /** 非玩家音效音量乘数（降至10%） */
    private static final float OTHER_SOUND_MULTIPLIER = 0.10F;
    /** 玩家类音效（心跳）音量乘数（保持100%不变） */
    private static final float HEART_SOUND_MULTIPLIER = 1.0F;
    /** 进入隐秘状态前的原始音量备份 */
    private static final Map<SoundSource, Double> ORIGINAL_OPTIONS = new EnumMap<>(SoundSource.class);
    /** 当前是否处于隐秘状态 */
    private static boolean active = false;
    /** 客户端是否应开启 noClip（穿墙尝试或穿墙锁定） */
    private static boolean phaseNoClip = false;
    /** 是否处于进入墙体后的穿墙锁定状态 */
    private static boolean phaseLocked = false;
    /** 是否处于松开使用键/被沉默后的墙内滞留状态 */
    private static boolean phaseStalled = false;
    /** 穿墙锁定时服务端固定的视角 */
    private static float lockedYaw = 0.0F;
    private static float lockedPitch = 0.0F;
    /** 服务端同步的穿墙水平速度 */
    private static double phaseSpeedMultiplier = DEFAULT_PHASE_SPEED;
    /** 穿墙期间强制第一人称前的原视角，用于结束后恢复 */
    private static CameraType previousPerspective = null;
    /** 穿墙期间客户端原本的无重力状态，用于结束后恢复 */
    private static Boolean previousNoGravity = null;
    /** 虚化临时接管客户端 noClip 前的原状态，用于恢复创造/旁观/指令提供的原版穿墙视角 */
    private static Boolean previousNoClip = null;

    private static void clearCurrentMotion(Minecraft client) {
        if (client.player == null) {
            return;
        }
        client.player.setDeltaMovement(0.0D, 0.0D, 0.0D);
        client.player.hurtMarked = true;
        client.player.fallDistance = 0.0F;
    }
    private ThroughClientManager() {
    }

    /**
     * 设置隐秘（不可见）状态，控制音效音量降低/恢复。
     * @param invisible    是否进入隐秘状态
     * @param fadeOutTicks 淡出tick数（当前未使用，保留用于未来扩展）
     */
    public static void setInvisible(boolean invisible, int fadeOutTicks) {
        setState(invisible, false, false, false, 0.0F, 0.0F, DEFAULT_PHASE_SPEED, fadeOutTicks);
    }

    /**
     * 设置完整隐秘状态，同步穿墙 noClip、锁定输入和锁定视角。
     */
    public static void setState(boolean invisible, boolean newPhaseNoClip, boolean newPhaseLocked, boolean newPhaseStalled, float newLockedYaw, float newLockedPitch, double newPhaseSpeedMultiplier, int fadeOutTicks) {
        Minecraft client = Minecraft.getInstance();
        if (invisible != active) {
            if (client == null) {
                active = invisible;
            } else if (invisible) {
                storeOriginalOptions(client);
                setCategoryOptions(client, OTHER_SOUND_MULTIPLIER, HEART_SOUND_MULTIPLIER);
                active = true;
            } else {
                restoreOriginalOptions(client);
                active = false;
            }
        }

        if (newPhaseStalled && !phaseStalled && client != null) {
            clearCurrentMotion(client);
        }

        phaseNoClip = newPhaseNoClip;
        phaseLocked = newPhaseLocked;
        phaseStalled = newPhaseStalled;
        lockedYaw = newLockedYaw;
        lockedPitch = newLockedPitch;
        phaseSpeedMultiplier = Math.max(0.0D, newPhaseSpeedMultiplier);
    }

    /** 每tick调用，维护客户端 noClip、禁用侧移/跳跃并锁定视角。 */
    public static void tick() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return;
        }

        if (phaseNoClip) {
            applyPhaseNoClip(client);
            client.player.fallDistance = 0.0F;
            enableGravityLock(client);
            forceFirstPersonPerspective(client);
        } else {
            restoreGravityLock(client);
            restorePerspective(client);
            restorePhaseNoClip(client);
        }

        if (phaseLocked) {
            client.player.setYRot(lockedYaw);
            client.player.setXRot(lockedPitch);
            client.options.keyLeft.setDown(false);
            client.options.keyRight.setDown(false);
            client.options.keyJump.setDown(false);
            if (phaseStalled) {
                client.options.keyUp.setDown(false);
                client.options.keyDown.setDown(false);
                client.options.keySprint.setDown(false);
                stopMotionWhenPhaseMovementStops();
            } else {
                constrainPhaseVelocity(client);
            }
        }
    }

     public static boolean isPhaseLocked() {
        return phaseLocked;
    }

    public static boolean isPhaseStalled() {
        return phaseStalled;
    }

    public static double getPhaseInputMultiplier() {
        if (phaseSpeedMultiplier <= 0.0D) {
            return 0.0D;
        }
        return phaseSpeedMultiplier / DEFAULT_PHASE_SPEED;
    }

    public static void stopMotionWhenPhaseMovementStops() {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null || !phaseLocked) {
            return;
        }
        if (phaseStalled || isPhaseMovementStopped(client)) {
            clearCurrentMotion(client);
        }
    }

    private static boolean isPhaseMovementStopped(Minecraft client) {
        return !client.options.keyUp.isDown()
                && !client.options.keyDown.isDown()
                && !client.options.keyShift.isDown();
    }

    private static void constrainPhaseVelocity(Minecraft client) {
        Vec3 velocity = client.player.getDeltaMovement();
        double maxSpeed = Math.max(0.0D, phaseSpeedMultiplier);
        if (maxSpeed <= 0.0D) {
            clearCurrentMotion(client);
            return;
        }

        double yawRadians = Math.toRadians(lockedYaw);
        Vec3 forward = new Vec3(-Math.sin(yawRadians), 0.0D, Math.cos(yawRadians));
        double forwardSpeed = velocity.x * forward.x + velocity.z * forward.z;
        forwardSpeed = Math.max(-maxSpeed, Math.min(maxSpeed, forwardSpeed));
        client.player.setDeltaMovement(forward.scale(forwardSpeed));
    }

    public static boolean shouldIgnorePhaseCollision(Entity entity, BlockPos pos) {
        if (!phaseNoClip || entity == null) {
            return false;
        }
        int feetY = BlockPos.containing(entity.getX(), entity.getY() + 0.05D, entity.getZ()).getY();
        int headY = BlockPos.containing(entity.getBoundingBox().maxX, entity.getBoundingBox().maxY, entity.getBoundingBox().maxZ).getY();
        return pos.getY() >= feetY && pos.getY() <= headY;
    }

    private static void applyPhaseNoClip(Minecraft client) {
        if (previousNoClip == null) {
            previousNoClip = client.player.noPhysics;
        }
        client.player.noPhysics = false;//shouldEnableClientPhasePerspective(client);
    }

    private static void restorePhaseNoClip(Minecraft client) {
        if (previousNoClip == null) {
            return;
        }
        client.player.noPhysics = previousNoClip;
        previousNoClip = null;
    }

    private static boolean shouldEnableClientPhasePerspective(Minecraft client) {
        return client.player.isCreative() || client.player.isSpectator();
    }

    private static void forceFirstPersonPerspective(Minecraft client) {
        if (previousPerspective == null) {
            previousPerspective = client.options.getCameraType();
        }
        if (!client.options.getCameraType().isFirstPerson()) {
            client.options.setCameraType(CameraType.FIRST_PERSON);
        }
    }

    private static void enableGravityLock(Minecraft client) {
        if (previousNoGravity == null) {
            previousNoGravity = client.player.isNoGravity();
        }
        client.player.setNoGravity(true);
        var velocity = client.player.getDeltaMovement();
        if (velocity.y != 0.0D) {
            client.player.setDeltaMovement(velocity.x, 0.0D, velocity.z);
        }
    }

    private static void restoreGravityLock(Minecraft client) {
        if (previousNoGravity == null) {
            return;
        }
        client.player.setNoGravity(previousNoGravity);
        previousNoGravity = null;
        client.player.fallDistance = 0.0F;
    }

    private static void restorePerspective(Minecraft client) {
        if (previousPerspective == null) {
            return;
        }
        client.options.setCameraType(previousPerspective);
        previousPerspective = null;
    }

    private static void storeOriginalOptions(Minecraft client) {
        ORIGINAL_OPTIONS.clear();
        for (SoundSource category : SoundSource.values()) {
            ORIGINAL_OPTIONS.put(category, client.options.getSoundSourceOptionInstance(category).get());
        }
    }

    private static void setCategoryOptions(Minecraft client, float otherSoundMultiplier, float heartSoundMultiplier) {
        for (SoundSource category : SoundSource.values()) {
            if (category == SoundSource.MASTER) {
                continue;
            }
            double original = ORIGINAL_OPTIONS.getOrDefault(category, client.options.getSoundSourceOptionInstance(category).get());
            double multiplier = category == SoundSource.PLAYERS ? heartSoundMultiplier : otherSoundMultiplier;
            client.options.getSoundSourceOptionInstance(category).set(original * multiplier);
        }
    }

    private static void restoreOriginalOptions(Minecraft client) {
        for (Map.Entry<SoundSource, Double> entry : ORIGINAL_OPTIONS.entrySet()) {
            client.options.getSoundSourceOptionInstance(entry.getKey()).set(entry.getValue());
        }
        ORIGINAL_OPTIONS.clear();
    }
}
