package com.kuilunfuzhe.monvhua.features.portal;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class PortalTransform {
    private PortalTransform() {
    }

    public static float yawDelta(Direction sourceFacing, Direction targetFacing) {
        return Mth.wrapDegrees(mapYaw(0.0F, sourceFacing, targetFacing));
    }

    public static Vec3 mapPosition(Vec3 position,
                                    Vec3 sourceCenter,
                                    Direction sourceFacing,
                                    Vec3 targetCenter,
                                    Direction targetFacing) {
        return mapPoint(
                position,
                PortalFrame.centered(sourceCenter, sourceFacing, 1, 1),
                PortalFrame.centered(targetCenter, targetFacing, 1, 1)
        );
    }

    public static Vec3 mapPoint(Vec3 position, PortalFrame source, PortalFrame target) {
        return target.center().add(mapVector(position.subtract(source.center()), source, target));
    }

    public static Vec3 mapPointToExitSide(Vec3 position, PortalFrame source, PortalFrame target, double minimumExitOffset) {
        return moveToNormalSide(mapPoint(position, source, target), target, minimumExitOffset);
    }

    public static Vec3 mapPointForView(Vec3 position, PortalFrame source, PortalFrame target, double minimumDepth) {
        Vec3 local = position.subtract(source.center());
        double width = local.dot(source.widthAxis());
        double height = local.dot(source.heightAxis());
        double depth = local.dot(source.normal());
        double safeDepth = withSignedMinimum(depth, minimumDepth);
        return target.center()
                .add(target.widthAxis().scale(-width))
                .add(target.heightAxis().scale(height))
                .add(target.contentNormal().scale(safeDepth));
    }

    private static double withSignedMinimum(double value, double minimumMagnitude) {
        double safeMinimum = Math.max(0.0D, minimumMagnitude);
        if (Math.abs(value) >= safeMinimum) {
            return value;
        }
        return value < 0.0D ? -safeMinimum : safeMinimum;
    }

    public static Vec3 moveToNormalSide(Vec3 position, PortalFrame frame, double minimumOffset) {
        Vec3 normal = frame.normal();
        double currentOffset = position.subtract(frame.center()).dot(normal);
        double targetOffset = Math.max(Math.abs(currentOffset), Math.max(0.0D, minimumOffset));
        return position.add(normal.scale(targetOffset - currentOffset));
    }

    public static Vec3 mapPointFrontToFront(Vec3 position, PortalFrame source, PortalFrame target) {
        return target.center().add(mapVectorFrontToFront(position.subtract(source.center()), source, target));
    }

    public static Vec3 mapVector(Vec3 vector, PortalFrame source, PortalFrame target) {
        double width = vector.dot(source.widthAxis());
        double height = vector.dot(source.heightAxis());
        double normal = vector.dot(source.normal());
        return target.widthAxis().scale(-width)
                .add(target.heightAxis().scale(height))
                .add(target.contentNormal().scale(normal));
    }

    public static Vec3 mapVectorFrontToFront(Vec3 vector, PortalFrame source, PortalFrame target) {
        double width = vector.dot(source.widthAxis());
        double height = vector.dot(source.heightAxis());
        double normal = vector.dot(source.normal());
        return target.widthAxis().scale(width)
                .add(target.heightAxis().scale(height))
                .add(target.normal().scale(normal));
    }

    public static Vec3 mapVector(Vec3 vector, Direction sourceFacing, Direction targetFacing) {
        return mapVector(
                vector,
                PortalFrame.centered(Vec3.ZERO, sourceFacing, 1, 1),
                PortalFrame.centered(Vec3.ZERO, targetFacing, 1, 1)
        );
    }

    public static Vec3 mapVectorFrontToFront(Vec3 vector, Direction sourceFacing, Direction targetFacing) {
        return mapVectorFrontToFront(
                vector,
                PortalFrame.centered(Vec3.ZERO, sourceFacing, 1, 1),
                PortalFrame.centered(Vec3.ZERO, targetFacing, 1, 1)
        );
    }

    public static float mapYaw(float yaw, Direction sourceFacing, Direction targetFacing) {
        return mapRotation(yaw, 0.0F, sourceFacing, targetFacing).yaw();
    }

    public static Rotation mapRotation(float yaw, float pitch, Direction sourceFacing, Direction targetFacing) {
        return rotationFromVector(mapVector(Vec3.directionFromRotation(pitch, yaw), sourceFacing, targetFacing));
    }

    public static Rotation mapRotationFrontToFront(float yaw, float pitch, Direction sourceFacing, Direction targetFacing) {
        return rotationFromVector(mapVectorFrontToFront(Vec3.directionFromRotation(pitch, yaw), sourceFacing, targetFacing));
    }

    public static Rotation mapRotation(float yaw, float pitch, PortalFrame source, PortalFrame target) {
        return rotationFromVector(mapVector(Vec3.directionFromRotation(pitch, yaw), source, target));
    }

    public static Vec3 normal(Direction direction) {
        return PortalFrame.normal(direction);
    }

    public static Vec3 surfaceWidthAxis(Direction facing) {
        return PortalFrame.gridWidthAxis(facing);
    }

    public static Vec3 surfaceHeightAxis(Direction facing) {
        return PortalFrame.gridHeightAxis(facing);
    }

    public static Rotation rotationFromVector(Vec3 vector) {
        double horizontal = Math.sqrt(vector.x * vector.x + vector.z * vector.z);
        if (horizontal < 1.0E-6D) {
            if (Math.abs(vector.y) < 1.0E-6D) {
                return new Rotation(0.0F, 0.0F);
            }
            return new Rotation(0.0F, vector.y > 0.0D ? -90.0F : 90.0F);
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-vector.x, vector.z));
        float pitch = (float) Math.toDegrees(Math.atan2(-vector.y, horizontal));
        return new Rotation(
                Mth.wrapDegrees(yaw),
                Mth.clamp(pitch, -90.0F, 90.0F)
        );
    }

    public record Rotation(float yaw, float pitch) {
    }
}
