package com.kuilunfuzhe.monvhua.features.evil_eyes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public record WallEyeSurface(BlockPos block, Direction face) {
    public static final String VIEW_MODE = "wall_eye";
    public static final int LIGHT_RADIUS = 16;
    public static final float HALF_SIZE = 0.34F;

    public Vec3 normal() {
        return new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
    }

    public Vec3 center() {
        return Vec3.atCenterOf(block).add(normal().scale(0.503));
    }

    public Vec3 camera() {
        return center().add(normal().scale(0.28));
    }

    public boolean matches(BlockHitResult hit) {
        if (hit.getType() != HitResult.Type.BLOCK || !block.equals(hit.getBlockPos()) || face != hit.getDirection()) return false;
        Vec3 offset = hit.getLocation().subtract(center());
        return Math.abs(offset.x) <= HALF_SIZE && Math.abs(offset.y) <= HALF_SIZE && Math.abs(offset.z) <= HALF_SIZE;
    }
}
