package com.kuilunfuzhe.monvhua.features.swing;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/** Local neighbors for model/AO queries, transformed world coordinates for light and biome tint. */
public record SwingRenderWorld(SwingStructureSpace space, BlockAndTintGetter parent) implements BlockAndTintGetter {
    private BlockPos worldPos(BlockPos local) { return BlockPos.containing(space.toWorld(Vec3.atLowerCornerOf(local))); }
    @Override public BlockState getBlockState(BlockPos pos) { return space.structure().blockWorld().getBlockState(pos); }
    @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
    @Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
    @Override public int getHeight() { return space.structure().blockWorld().getHeight(); }
    @Override public int getMinY() { return space.structure().blockWorld().getMinY(); }
    @Override public LevelLightEngine getLightEngine() { return parent.getLightEngine(); }
    @Override public int getBrightness(LightLayer type, BlockPos pos) {
        return Math.max(type == LightLayer.BLOCK ? getBlockState(pos).getLightEmission() : 0,
                parent.getBrightness(type, worldPos(pos)));
    }
    @Override public int getRawBrightness(BlockPos pos, int ambientDarkness) { return parent.getRawBrightness(worldPos(pos), ambientDarkness); }
    @Override public int getBlockTint(BlockPos pos, ColorResolver resolver) { return parent.getBlockTint(worldPos(pos), resolver); }
    @Override public float getShade(Direction direction, boolean shaded) {
        if (!shaded) return parent.getShade(direction, false);
        Vec3 normal = SwingTransform.rotate(Vec3.atLowerCornerOf(direction.getUnitVec3i()), space.angle(), space.zAxis());
        // Blend world-axis face lighting continuously as the structure rotates.
        double x = normal.x * normal.x, y = normal.y * normal.y, z = normal.z * normal.z;
        return (float) (x * parent.getShade(normal.x < 0 ? Direction.WEST : Direction.EAST, true)
                + y * parent.getShade(normal.y < 0 ? Direction.DOWN : Direction.UP, true)
                + z * parent.getShade(normal.z < 0 ? Direction.NORTH : Direction.SOUTH, true));
    }
}
