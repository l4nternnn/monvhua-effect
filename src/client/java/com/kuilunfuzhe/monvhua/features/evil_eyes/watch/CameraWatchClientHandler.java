package com.kuilunfuzhe.monvhua.features.evil_eyes.watch;

import com.kuilunfuzhe.monvhua.features.evil_eyes.Evil_EyesClient;
import com.kuilunfuzhe.monvhua.features.evil_eyes.WallEyeSurface;
import com.kuilunfuzhe.monvhua.network.SafeClientNetworking;
import com.kuilunfuzhe.monvhua.network.camerawatch.CameraWatchStopC2SPacket;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * 多人联机摄像机观看客户端处理器。
 * 通过指数插值平滑跟随服务器推送的摄像机位置和朝向，
 * 支持Shift键退出观看模式（上升沿触发防重复发送）。
 */
public class CameraWatchClientHandler {

    /** 充当虚拟摄像机的实体（匿名ArmorStand子类） */
    private static Entity dummyCamera = null;
    /** 服务器推送的目标摄像机位置 */
    private static Vec3 targetPos = null;
    /** 服务器推送的目标偏航角和俯仰角 */
    private static float targetYaw = 0, targetPitch = 0;
    /** 是否拥有有效目标（用于判断是否处于观看模式） */
    private static boolean hasValidTarget = false;
    /** 上一tick的潜行状态，用于上升沿检测 */
    private static boolean lastSneak = false;
    private static CameraType previousWallEyePerspective;
    private static Vec3 wallEyeNormal;

    public static void onWallEyeStart(Vec3 pos, float yaw, float pitch) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.player == null) return;
        if (!isWallEyeActive()) previousWallEyePerspective = client.options.getCameraType();
        wallEyeNormal = findWallEyeNormal(pos);
        client.options.setCameraType(CameraType.FIRST_PERSON);
        onCameraUpdate(pos, yaw, pitch);
    }

    private static Vec3 findWallEyeNormal(Vec3 position) {
        // The fixed camera is in the air block directly in front of the eye.
        // Reconstruct the six candidate eye positions using the shared placement geometry.
        BlockPos air = BlockPos.containing(position);
        for (Direction face : Direction.values()) {
            WallEyeSurface surface = new WallEyeSurface(air.relative(face.getOpposite()), face);
            if (surface.camera().distanceToSqr(position) < 1e-8) return surface.normal();
        }
        return null;
    }

    public static boolean turnWallEye(double dx, double dy) {
        if (!isWallEyeActive()) return false;
        if (wallEyeNormal == null) return true;

        // MouseHandler supplies deltas after applying the player's sensitivity and inversion.
        float yaw = Mth.wrapDegrees(targetYaw + (float) (dx * 0.15));
        float pitch = Mth.clamp(targetPitch + (float) (dy * 0.15), -90f, 90f);
        Vec3 requested = Vec3.directionFromRotation(pitch, yaw);
        double alignment = wallEyeNormal.dot(requested);
        // cos(60 degrees) = 0.5; limit the combined 3D angle around the face normal.
        if (alignment < 0.5) {
            Vec3 tangent = requested.subtract(wallEyeNormal.scale(alignment)).normalize();
            if (tangent.lengthSqr() < 0.5) return true;
            Vec3 limited = wallEyeNormal.scale(0.5).add(tangent.scale(Math.sqrt(0.75)));
            yaw = (float) Math.toDegrees(Math.atan2(-limited.x, limited.z));
            pitch = (float) -Math.toDegrees(Math.asin(limited.y));
        }
        targetYaw = yaw;
        targetPitch = pitch;
        if (dummyCamera != null) {
            dummyCamera.snapTo(targetPos.x, targetPos.y, targetPos.z, yaw, pitch);
        }
        return true;
    }

    public static boolean isWallEyeActive() {
        return previousWallEyePerspective != null;
    }

    public static Vec3 fixedPosition(Entity focusedEntity) {
        return isWallEyeActive() && focusedEntity != null && focusedEntity == dummyCamera ? targetPos : null;
    }

    /**
     * 接收服务器推送的摄像机位置更新。
     * 存储目标坐标用于后续逐帧平滑插值。
     *
     * @param pos   目标位置
     * @param yaw   目标偏航角
     * @param pitch 目标俯仰角
     */
    public static void onCameraUpdate(Vec3 pos, float yaw, float pitch) {
        if (!hasValidTarget) {
            Evil_EyesClient.exitViewMode(Minecraft.getInstance());
        }
        targetPos = pos;
        targetYaw = yaw;
        targetPitch = pitch;
        hasValidTarget = true;
    }

    /**
     * 解除摄像机绑定，清空所有状态并将相机归还给玩家。
     */
    public static void onUnbind() {
        Minecraft client = Minecraft.getInstance();
        if (isWallEyeActive()) {
            client.options.setCameraType(previousWallEyePerspective);
            previousWallEyePerspective = null;
            wallEyeNormal = null;
        }
        if (client.cameraEntity == dummyCamera) client.cameraEntity = client.player;
        dummyCamera = null;
        hasValidTarget = false;
        targetPos = null;
        lastSneak = false;
    }

    /**
     * 判断当前是否处于活跃的摄像机观看模式。
     * @return true表示正在观看
     */
    public static boolean isActive() {
        return hasValidTarget && dummyCamera != null;
    }

    /** 注册客户端tick事件，实现平滑跟随和Shift退出 */
    public static void initialize() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.level == null || client.player == null) return;

            if (isWallEyeActive()) {
                client.options.setCameraType(CameraType.FIRST_PERSON);
            }

            // Shift 退出观看（上升沿触发，防重复发送）
            boolean sneak = isWallEyeActive() ? client.options.keyShift.isDown() : client.player.isShiftKeyDown();
            if (hasValidTarget && sneak && !lastSneak) {
                lastSneak = true;
                SafeClientNetworking.send(new CameraWatchStopC2SPacket());
                return;
            }
            lastSneak = sneak;

            if (!hasValidTarget || targetPos == null) return;

            if (dummyCamera == null) {
                dummyCamera = new Entity(EntityType.ARMOR_STAND, client.level) {
                    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
                    @Override public boolean hurtServer(ServerLevel world, DamageSource source, float amount) { return false; }
                    @Override protected void readAdditionalSaveData(ValueInput view) {}
                    @Override protected void addAdditionalSaveData(ValueOutput view) {}
                };
                dummyCamera.setInvisible(true);
                dummyCamera.snapTo(targetPos.x, targetPos.y, targetPos.z, targetYaw, targetPitch);
                client.cameraEntity = dummyCamera;
                return;
            }

            if (isWallEyeActive()) {
                dummyCamera.snapTo(targetPos.x, targetPos.y, targetPos.z, targetYaw, targetPitch);
                client.cameraEntity = dummyCamera;
                return;
            }

            Vec3 current = dummyCamera.position();
            // 指数插值平滑：位置插值系数0.7，旋转插值系数0.6，产生渐进跟随效果
            double nx = current.x + (targetPos.x - current.x) * 0.7;
            double ny = current.y + (targetPos.y - current.y) * 0.7;
            double nz = current.z + (targetPos.z - current.z) * 0.7;
            float nyaw = dummyCamera.getYRot() + Mth.wrapDegrees(targetYaw - dummyCamera.getYRot()) * 0.6f;
            float npitch = dummyCamera.getXRot() + Mth.clamp(targetPitch - dummyCamera.getXRot(), -180, 180) * 0.6f;

            dummyCamera.snapTo(nx, ny, nz, nyaw, npitch);

            if (client.cameraEntity != dummyCamera) {
                client.cameraEntity = dummyCamera;
            }
        });
    }
}
