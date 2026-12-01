package com.kuilunfuzhe.monvhua.features.gravity;

import com.mojang.math.OctahedralGroup;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class InvertedBlockShapeTransform {
    private static final Map<VoxelShape, VoxelShape> MIRRORED_SHAPES = new ConcurrentHashMap<>();

    private InvertedBlockShapeTransform() {
    }

    public static boolean shouldMirror(BlockGetter world, BlockPos pos) {
        return InvertedBlockContext.shouldMirror(world, pos);
    }

    public static VoxelShape mirror(VoxelShape shape) {
        if (shape == null || shape.isEmpty() || shape == Shapes.block()) {
            return shape;
        }
        return MIRRORED_SHAPES.computeIfAbsent(shape, key -> Shapes.rotate(key, OctahedralGroup.INVERT_Y).optimize());
    }
}
