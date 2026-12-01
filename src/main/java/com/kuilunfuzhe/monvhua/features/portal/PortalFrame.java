package com.kuilunfuzhe.monvhua.features.portal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public record PortalFrame(Vec3 center,
                          Vec3 widthAxis,
                          Vec3 heightAxis,
                          Vec3 normal,
                          Vec3 contentNormal,
                          int width,
                          int height) {
    public PortalFrame {
        width = Math.max(1, width);
        height = Math.max(1, height);
        widthAxis = widthAxis.normalize();
        heightAxis = heightAxis.normalize();
        normal = widthAxis.cross(heightAxis).normalize();
        contentNormal = normal.scale(-1.0D);
    }

    public static PortalFrame of(BlockPos origin, Direction facing, int width, int height) {
        Direction direction = facing == null ? Direction.NORTH : facing;
        int safeWidth = Math.max(1, width);
        int safeHeight = Math.max(1, height);
        Vec3 center = Vec3.atCenterOf(origin)
                .add(gridWidthAxis(direction).scale((safeWidth - 1) * 0.5D))
                .add(gridHeightAxis(direction).scale((safeHeight - 1) * 0.5D));
        return centered(center, direction, safeWidth, safeHeight);
    }

    public static PortalFrame local(Direction facing, int width, int height) {
        return of(BlockPos.ZERO, facing, width, height);
    }

    public static PortalFrame centered(Vec3 center, Direction facing, int width, int height) {
        Direction direction = facing == null ? Direction.NORTH : facing;
        return new PortalFrame(
                center,
                orientedWidthAxis(direction),
                orientedHeightAxis(direction),
                normal(direction),
                normal(direction).scale(-1.0D),
                width,
                height
        );
    }

    public boolean containsBlock(BlockPos pos) {
        if (pos == null) {
            return false;
        }
        Vec3 local = Vec3.atCenterOf(pos).subtract(center);
        return Math.abs(local.dot(normal)) <= 0.501D
                && containsProjection(Vec3.atCenterOf(pos), 0.0D);
    }

    public boolean containsProjection(Vec3 pos, double margin) {
        Vec3 local = pos.subtract(center);
        return Math.abs(local.dot(widthAxis)) <= width * 0.5D + margin
                && Math.abs(local.dot(heightAxis)) <= height * 0.5D + margin;
    }

    public static Vec3 normal(Direction direction) {
        Direction facing = direction == null ? Direction.NORTH : direction;
        return new Vec3(facing.getStepX(), facing.getStepY(), facing.getStepZ());
    }

    public static Vec3 gridWidthAxis(Direction facing) {
        Direction direction = facing == null ? Direction.NORTH : facing;
        return direction.getAxis() == Direction.Axis.X
                ? new Vec3(0.0D, 0.0D, 1.0D)
                : new Vec3(1.0D, 0.0D, 0.0D);
    }

    public static Vec3 gridHeightAxis(Direction facing) {
        Direction direction = facing == null ? Direction.NORTH : facing;
        return direction.getAxis() == Direction.Axis.Y
                ? new Vec3(0.0D, 0.0D, 1.0D)
                : new Vec3(0.0D, 1.0D, 0.0D);
    }

    private static Vec3 orientedWidthAxis(Direction facing) {
        return switch (facing) {
            case NORTH -> new Vec3(-1.0D, 0.0D, 0.0D);
            case SOUTH -> new Vec3(1.0D, 0.0D, 0.0D);
            case WEST -> new Vec3(0.0D, 0.0D, 1.0D);
            case EAST -> new Vec3(0.0D, 0.0D, -1.0D);
            case UP -> new Vec3(-1.0D, 0.0D, 0.0D);
            case DOWN -> new Vec3(1.0D, 0.0D, 0.0D);
        };
    }

    private static Vec3 orientedHeightAxis(Direction facing) {
        return facing.getAxis() == Direction.Axis.Y
                ? new Vec3(0.0D, 0.0D, 1.0D)
                : new Vec3(0.0D, 1.0D, 0.0D);
    }
}
