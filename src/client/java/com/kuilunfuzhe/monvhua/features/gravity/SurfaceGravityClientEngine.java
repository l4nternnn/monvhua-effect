package com.kuilunfuzhe.monvhua.features.gravity;

import com.kuilunfuzhe.monvhua.network.SafeClientNetworking;
import com.kuilunfuzhe.monvhua.features.gravity.network.GravityPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class SurfaceGravityClientEngine {
    private static final Vector3f CAMERA_LOCAL_FORWARD = new Vector3f(0.0F, 0.0F, -1.0F);
    private static final Vector3f CAMERA_LOCAL_UP = new Vector3f(0.0F, 1.0F, 0.0F);
    private static final Vector3f CAMERA_LOCAL_LEFT = new Vector3f(-1.0F, 0.0F, 0.0F);

    private static float lastSyncedYaw = Float.NaN;
    private static float lastSyncedPitch = Float.NaN;
    private static int syncCooldown;

    private SurfaceGravityClientEngine() {
    }

    public static boolean isActive(Entity entity) {
        Minecraft client = Minecraft.getInstance();
        return entity != null && client.player == entity && GravityMagic.hasNonNormalSurfaceGravity(entity);
    }

    public static boolean isRenderActive(Entity entity) {
        return entity != null && GravityMagic.hasNonNormalSurfaceGravity(entity);
    }

    public static Vec3 eyePos(Entity entity, float tickProgress) {
        return GravityMagic.getSurfaceEyePos(entity, tickProgress);
    }

    public static Vec3 look(Entity entity) {
        return GravityMagic.getSurfaceLook(entity);
    }

    public static HitResult raycast(Minecraft client, float tickProgress) {
        if (client == null || client.level == null || client.player == null || !isActive(client.player)) {
            return null;
        }
        LocalPlayer player = client.player;
        double blockReach = player.blockInteractionRange();
        double entityReach = player.entityInteractionRange();
        double reach = Math.max(blockReach, entityReach);
        Vec3 start = eyePos(player, tickProgress);
        Vec3 look = look(player);
        Vec3 end = start.add(look.scale(reach));

        BlockHitResult blockHit = client.level.clip(new ClipContext(
                start,
                end,
                ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE,
                player
        ));
        double blockDistanceSq = blockHit.getType() == HitResult.Type.MISS ? reach * reach : start.distanceToSqr(blockHit.getLocation());
        double entityMaxSq = entityReach * entityReach;
        Vec3 entityEnd = start.add(look.scale(entityReach));
        AABB searchBox = player.getBoundingBox().expandTowards(look.scale(entityReach)).inflate(1.0D);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                player,
                start,
                entityEnd,
                searchBox,
                entity -> !entity.isSpectator() && entity.isPickable(),
                entityMaxSq
        );
        if (entityHit != null && start.distanceToSqr(entityHit.getLocation()) <= blockDistanceSq) {
            return entityHit;
        }
        return blockHit;
    }

    public static Quaternionf modelRotation(Entity entity) {
        Direction direction = GravityMagic.getSurfaceGravityDirection(entity);
        return SurfaceGravityBasis.modelRotation(direction);
    }

    public static void applyCamera(Entity entity, Quaternionf rotation, Vector3f horizontalPlane, Vector3f verticalPlane, Vector3f diagonalPlane, boolean inverseView) {
        GravityMagic.SurfaceView view = GravityMagic.getSurfaceView(entity);
        if (view == null) {
            return;
        }

        float cameraYaw = inverseView ? view.localYaw() + 180.0F : view.localYaw();
        float cameraPitch = inverseView ? -view.localPitch() : view.localPitch();
        rotation.set(SurfaceGravityBasis.cameraRotation(view.downDirection(), cameraYaw, cameraPitch));
        horizontalPlane.set(CAMERA_LOCAL_FORWARD).rotate(rotation).normalize();
        verticalPlane.set(CAMERA_LOCAL_UP).rotate(rotation).normalize();
        diagonalPlane.set(CAMERA_LOCAL_LEFT).rotate(rotation).normalize();
    }

    public static void onLookInput(Entity entity, double cursorDeltaX, double cursorDeltaY) {
        if (!isActive(entity)) {
            return;
        }
        GravityMagic.SurfaceView view = GravityMagic.getSurfaceView(entity);
        if (view == null) {
            return;
        }
        float nextYaw = view.localYaw() + (float) cursorDeltaX * 0.15F;
        float nextPitch = Math.clamp(view.localPitch() + (float) cursorDeltaY * 0.15F, -89.0F, 89.0F);
        GravityMagic.setSurfaceLook(entity, nextYaw, nextPitch);
        syncLook(entity, nextYaw, nextPitch, false);
    }

    public static void tick(Minecraft client) {
        if (client.player == null || !isActive(client.player)) {
            lastSyncedYaw = Float.NaN;
            lastSyncedPitch = Float.NaN;
            syncCooldown = 0;
            return;
        }
        GravityMagic.SurfaceView view = GravityMagic.getSurfaceView(client.player);
        if (view != null) {
            syncLook(client.player, view.localYaw(), view.localPitch(), true);
        }
    }

    private static void syncLook(Entity entity, float localYaw, float localPitch, boolean periodic) {
        if (!isActive(entity)) {
            return;
        }
        if (syncCooldown > 0) {
            syncCooldown--;
        }
        boolean changed = Float.isNaN(lastSyncedYaw)
                || Math.abs(localYaw - lastSyncedYaw) > 0.1F
                || Math.abs(localPitch - lastSyncedPitch) > 0.1F;
        if (!changed && (!periodic || syncCooldown > 0)) {
            return;
        }
        lastSyncedYaw = localYaw;
        lastSyncedPitch = localPitch;
        syncCooldown = 5;
        SafeClientNetworking.send(new GravityPackets.SurfaceLookC2S(localYaw, localPitch));
    }
}
