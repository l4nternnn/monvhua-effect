package com.kuilunfuzhe.monvhua.features.gravity;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class SurfaceGravityCollision {
    private SurfaceGravityCollision() {
    }

    public static AABB boxAt(Entity entity, Direction downDirection, Vec3 pos) {
        EntityDimensions dimensions = entity.getDimensions(entity.getPose());
        return boxAt(pos, downDirection, dimensions.width(), dimensions.height());
    }

    public static AABB boxAt(Entity entity, Direction downDirection, Vec3 pos, Pose pose) {
        EntityDimensions dimensions = entity.getDimensions(pose);
        return boxAt(pos, downDirection, dimensions.width(), dimensions.height());
    }

    public static Vec3 eyePos(Entity entity, Direction downDirection, Vec3 pos) {
        Direction down = downDirection == null ? Direction.DOWN : downDirection;
        EntityDimensions dimensions = entity.getDimensions(entity.getPose());
        double eye = dimensions.eyeHeight();
        return switch (down) {
            case DOWN -> new Vec3(pos.x, pos.y + eye, pos.z);
            case UP -> new Vec3(pos.x, pos.y - eye, pos.z);
            case NORTH -> new Vec3(pos.x, pos.y, pos.z + eye);
            case SOUTH -> new Vec3(pos.x, pos.y, pos.z - eye);
            case WEST -> new Vec3(pos.x + eye, pos.y, pos.z);
            case EAST -> new Vec3(pos.x - eye, pos.y, pos.z);
        };
    }

    public static Vec3 eyePosFromBox(Entity entity, Direction downDirection, AABB box) {
        EntityDimensions dimensions = entity.getDimensions(entity.getPose());
        return eyePosFromBox(entity, downDirection, box, dimensions.eyeHeight());
    }

    public static Vec3 eyePosFromBox(Entity entity, Direction downDirection, AABB box, double eyeHeight) {
        Direction down = downDirection == null ? Direction.DOWN : downDirection;
        double eye = Math.max(0.0D, eyeHeight);
        double x = (box.minX + box.maxX) * 0.5D;
        double y = (box.minY + box.maxY) * 0.5D;
        double z = (box.minZ + box.maxZ) * 0.5D;
        return switch (down) {
            case DOWN -> new Vec3(x, box.minY + eye, z);
            case UP -> new Vec3(x, box.maxY - eye, z);
            case NORTH -> new Vec3(x, y, box.minZ + eye);
            case SOUTH -> new Vec3(x, y, box.maxZ - eye);
            case WEST -> new Vec3(box.minX + eye, y, z);
            case EAST -> new Vec3(box.maxX - eye, y, z);
        };
    }

    public static Vec3 anchorFromBox(Direction downDirection, AABB box) {
        Direction down = downDirection == null ? Direction.DOWN : downDirection;
        double x = (box.minX + box.maxX) * 0.5D;
        double y = (box.minY + box.maxY) * 0.5D;
        double z = (box.minZ + box.maxZ) * 0.5D;
        return switch (down) {
            case DOWN -> new Vec3(x, box.minY, z);
            case UP -> new Vec3(x, box.maxY, z);
            case NORTH -> new Vec3(x, y, box.minZ);
            case SOUTH -> new Vec3(x, y, box.maxZ);
            case WEST -> new Vec3(box.minX, y, z);
            case EAST -> new Vec3(box.maxX, y, z);
        };
    }

    public static void syncPositionToBox(Entity entity, Direction downDirection) {
        if (entity == null) {
            return;
        }
        Vec3 anchor = anchorFromBox(downDirection, entity.getBoundingBox());
        entity.setPosRaw(anchor.x, anchor.y, anchor.z);
    }

    public static void setAnchorAndRefreshBox(Entity entity, Direction downDirection, Vec3 anchor) {
        if (entity == null || anchor == null) {
            return;
        }
        entity.setPosRaw(anchor.x, anchor.y, anchor.z);
        refreshBox(entity, downDirection);
    }

    public static Vec3 footPosForEye(Entity entity, Direction downDirection, Vec3 eyePos) {
        Direction down = downDirection == null ? Direction.DOWN : downDirection;
        EntityDimensions dimensions = entity.getDimensions(entity.getPose());
        double eye = dimensions.eyeHeight();
        return switch (down) {
            case DOWN -> new Vec3(eyePos.x, eyePos.y - eye, eyePos.z);
            case UP -> new Vec3(eyePos.x, eyePos.y + eye, eyePos.z);
            case NORTH -> new Vec3(eyePos.x, eyePos.y, eyePos.z - eye);
            case SOUTH -> new Vec3(eyePos.x, eyePos.y, eyePos.z + eye);
            case WEST -> new Vec3(eyePos.x - eye, eyePos.y, eyePos.z);
            case EAST -> new Vec3(eyePos.x + eye, eyePos.y, eyePos.z);
        };
    }

    public static void moveKeepingEye(Entity entity, Direction downDirection, Vec3 eyePos) {
        if (entity == null || eyePos == null) {
            return;
        }
        setAnchorAndRefreshBox(entity, downDirection, footPosForEye(entity, downDirection, eyePos));
    }

    public static void moveKeepingEyeOnSurface(Entity entity, Direction downDirection, Vec3 eyePos, Vec3 surfacePos) {
        if (entity == null || eyePos == null || surfacePos == null) {
            return;
        }
        Direction down = downDirection == null ? Direction.DOWN : downDirection;
        Vec3 anchor = footPosForEye(entity, down, eyePos);
        double gap = 0.002D;
        anchor = switch (down) {
            case DOWN -> new Vec3(anchor.x, surfacePos.y + gap, anchor.z);
            case UP -> new Vec3(anchor.x, surfacePos.y - gap, anchor.z);
            case NORTH -> new Vec3(anchor.x, anchor.y, surfacePos.z + gap);
            case SOUTH -> new Vec3(anchor.x, anchor.y, surfacePos.z - gap);
            case WEST -> new Vec3(surfacePos.x + gap, anchor.y, anchor.z);
            case EAST -> new Vec3(surfacePos.x - gap, anchor.y, anchor.z);
        };
        setAnchorAndRefreshBox(entity, down, anchor);
    }

    public static void refreshBox(Entity entity, Direction downDirection) {
        if (entity == null) {
            return;
        }
        entity.setBoundingBox(boxAt(entity, downDirection, entity.position()));
    }

    public static void restoreVanillaBox(Entity entity) {
        if (entity == null) {
            return;
        }
        EntityDimensions dimensions = entity.getDimensions(entity.getPose());
        entity.setBoundingBox(dimensions.makeBoundingBox(entity.position()));
    }

    private static AABB boxAt(Vec3 pos, Direction downDirection, float width, float height) {
        Direction down = downDirection == null ? Direction.DOWN : downDirection;
        double halfWidth = width * 0.5D;
        double x = pos.x;
        double y = pos.y;
        double z = pos.z;

        return switch (down) {
            case DOWN -> new AABB(x - halfWidth, y, z - halfWidth, x + halfWidth, y + height, z + halfWidth);
            case UP -> new AABB(x - halfWidth, y - height, z - halfWidth, x + halfWidth, y, z + halfWidth);
            case NORTH -> new AABB(x - halfWidth, y - halfWidth, z, x + halfWidth, y + halfWidth, z + height);
            case SOUTH -> new AABB(x - halfWidth, y - halfWidth, z - height, x + halfWidth, y + halfWidth, z);
            case WEST -> new AABB(x, y - halfWidth, z - halfWidth, x + height, y + halfWidth, z + halfWidth);
            case EAST -> new AABB(x - height, y - halfWidth, z - halfWidth, x, y + halfWidth, z + halfWidth);
        };
    }
}
