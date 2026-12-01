package com.kuilunfuzhe.monvhua.features.gravity;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

public final class SurfaceGravityBasis {
    private SurfaceGravityBasis() {
    }

    public static Basis of(Direction downDirection) {
        Direction down = downDirection == null ? Direction.DOWN : downDirection;
        Vec3 downVec = directionVector(down);
        Vec3 upVec = downVec.scale(-1.0D);
        Vec3 seedForward = switch (down) {
            case DOWN -> new Vec3(0.0D, 0.0D, 1.0D);
            case UP -> new Vec3(0.0D, 0.0D, -1.0D);
            case NORTH, SOUTH, EAST, WEST -> new Vec3(0.0D, 1.0D, 0.0D);
        };
        Vec3 forward = reject(seedForward, upVec);
        if (forward.lengthSqr() < 1.0E-8D) {
            forward = reject(new Vec3(0.0D, 0.0D, 1.0D), upVec);
        }
        forward = forward.normalize();
        Vec3 right = downVec.cross(forward).normalize();
        return new Basis(down, downVec, upVec, forward, right);
    }

    public static Vec3 directionVector(Direction direction) {
        return new Vec3(direction.getStepX(), direction.getStepY(), direction.getStepZ());
    }

    public static Direction dominantDirection(Vec3 vector) {
        if (vector == null || vector.lengthSqr() < 1.0E-8D) {
            return Direction.DOWN;
        }
        double absX = Math.abs(vector.x);
        double absY = Math.abs(vector.y);
        double absZ = Math.abs(vector.z);
        if (absX >= absY && absX >= absZ) {
            return vector.x >= 0.0D ? Direction.EAST : Direction.WEST;
        }
        if (absY >= absX && absY >= absZ) {
            return vector.y >= 0.0D ? Direction.UP : Direction.DOWN;
        }
        return vector.z >= 0.0D ? Direction.SOUTH : Direction.NORTH;
    }

    public static Vec3 eyePos(Entity entity, Direction downDirection, double baseX, double baseY, double baseZ) {
        return SurfaceGravityCollision.eyePos(entity, downDirection, new Vec3(baseX, baseY, baseZ));
    }

    public static Vec3 look(Direction downDirection, float localYaw, float localPitch) {
        Basis basis = of(downDirection);
        double pitchRad = Math.toRadians(localPitch);
        double yawRad = Math.toRadians(localYaw);
        double cosPitch = Math.cos(pitchRad);
        Vec3 look = basis.forward().scale(Math.cos(yawRad) * cosPitch)
                .add(basis.right().scale(Math.sin(yawRad) * cosPitch))
                .add(basis.up().scale(-Math.sin(pitchRad)));
        return look.lengthSqr() < 1.0E-8D ? basis.forward() : look.normalize();
    }

    public static LocalView localView(Direction downDirection, Vec3 worldLook) {
        Basis basis = of(downDirection);
        Vec3 look = worldLook == null || worldLook.lengthSqr() < 1.0E-8D ? basis.forward() : worldLook.normalize();
        double upAmount = Math.clamp(look.dot(basis.up()), -1.0D, 1.0D);
        float pitch = (float) Math.toDegrees(-Math.asin(upAmount));
        Vec3 horizontal = reject(look, basis.up());
        if (horizontal.lengthSqr() < 0.0625D) {
            return new LocalView(0.0F, 0.0F);
        } else {
            horizontal = horizontal.normalize();
        }
        float yaw = (float) Math.toDegrees(Math.atan2(horizontal.dot(basis.right()), horizontal.dot(basis.forward())));
        return new LocalView(yaw, Math.clamp(pitch, -89.0F, 89.0F));
    }

    public static Vec3 movementForward(Direction downDirection, float localYaw) {
        Basis basis = of(downDirection);
        double yawRad = Math.toRadians(localYaw);
        Vec3 forward = basis.forward().scale(Math.cos(yawRad)).add(basis.right().scale(Math.sin(yawRad)));
        return forward.lengthSqr() < 1.0E-8D ? basis.forward() : forward.normalize();
    }

    public static Vec3 movementRight(Direction downDirection, float localYaw) {
        Basis basis = of(downDirection);
        Vec3 forward = movementForward(downDirection, localYaw);
        Vec3 right = basis.down().cross(forward);
        return right.lengthSqr() < 1.0E-8D ? basis.right() : right.normalize();
    }

    public static Quaternionf cameraRotation(Direction downDirection, float localYaw, float localPitch) {
        Basis basis = of(downDirection);
        Vec3 look = look(downDirection, localYaw, localPitch);
        Vec3 right = basis.down().cross(look);
        if (right.lengthSqr() < 1.0E-8D) {
            right = basis.right();
        } else {
            right = right.normalize();
        }
        Vec3 cameraUp = right.cross(look).normalize();
        Vec3 left = right.scale(-1.0D);
        Matrix4f matrix = new Matrix4f(
                (float) -left.x, (float) -left.y, (float) -left.z, 0.0F,
                (float) cameraUp.x, (float) cameraUp.y, (float) cameraUp.z, 0.0F,
                (float) -look.x, (float) -look.y, (float) -look.z, 0.0F,
                0.0F, 0.0F, 0.0F, 1.0F
        );
        return matrix.getUnnormalizedRotation(new Quaternionf()).normalize();
    }

    public static Quaternionf modelRotation(Direction downDirection) {
        Basis basis = of(downDirection);
        Vec3 xAxis = basis.right().scale(-1.0D);
        Vec3 up = basis.up();
        Vec3 forward = basis.forward();
        Matrix4f matrix = new Matrix4f(
                (float) xAxis.x, (float) xAxis.y, (float) xAxis.z, 0.0F,
                (float) up.x, (float) up.y, (float) up.z, 0.0F,
                (float) forward.x, (float) forward.y, (float) forward.z, 0.0F,
                0.0F, 0.0F, 0.0F, 1.0F
        );
        return matrix.getUnnormalizedRotation(new Quaternionf()).normalize();
    }

    public static Vec3 reject(Vec3 vector, Vec3 axis) {
        return vector.subtract(axis.scale(vector.dot(axis)));
    }

    public record Basis(Direction downDirection, Vec3 down, Vec3 up, Vec3 forward, Vec3 right) {
    }

    public record LocalView(float yaw, float pitch) {
    }
}
