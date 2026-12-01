package com.kuilunfuzhe.monvhua.features.gravity;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class InvertedSupportWorldView implements LevelReader {
    private final LevelReader delegate;
    private final BlockPos anchor;

    public InvertedSupportWorldView(LevelReader delegate, BlockPos anchor) {
        this.delegate = delegate;
        this.anchor = anchor.immutable();
    }

    public static Direction flipDirection(BlockGetter world, Direction direction) {
        if (world instanceof InvertedSupportWorldView && direction.getAxis() == Direction.Axis.Y) {
            return direction.getOpposite();
        }
        return direction;
    }

    public static Direction flipVertical(Direction direction) {
        return direction.getAxis() == Direction.Axis.Y ? direction.getOpposite() : direction;
    }

    public static BlockPos offsetFromFlippedSurface(BlockPos pos, Direction direction) {
        return pos.relative(flipVertical(direction));
    }

    private BlockPos mirror(BlockPos pos) {
        int mirroredY = anchor.getY() * 2 - pos.getY();
        return new BlockPos(pos.getX(), mirroredY, pos.getZ());
    }

    @Override
    public BlockEntity getBlockEntity(BlockPos pos) {
        return delegate.getBlockEntity(mirror(pos));
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        return delegate.getBlockState(mirror(pos));
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        return delegate.getFluidState(mirror(pos));
    }

    @Override
    public int getHeight() {
        return delegate.getHeight();
    }

    @Override
    public int getMinY() {
        return delegate.getMinY();
    }

    @Override
    public float getShade(Direction direction, boolean shaded) {
        return delegate.getShade(flipDirection(this, direction), shaded);
    }

    @Override
    public LevelLightEngine getLightEngine() {
        return delegate.getLightEngine();
    }

    @Override
    public int getBlockTint(BlockPos pos, ColorResolver colorResolver) {
        return delegate.getBlockTint(mirror(pos), colorResolver);
    }

    @Override
    public WorldBorder getWorldBorder() {
        return delegate.getWorldBorder();
    }

    @Override
    public BlockGetter getChunkForCollisions(int chunkX, int chunkZ) {
        return delegate.getChunkForCollisions(chunkX, chunkZ);
    }

    @Override
    public List<VoxelShape> getEntityCollisions(Entity entity, AABB box) {
        return delegate.getEntityCollisions(entity, box);
    }

    @Override
    public ChunkAccess getChunk(int chunkX, int chunkZ, ChunkStatus leastStatus, boolean create) {
        return delegate.getChunk(chunkX, chunkZ, leastStatus, create);
    }

    @Override
    public boolean hasChunk(int chunkX, int chunkZ) {
        return delegate.hasChunk(chunkX, chunkZ);
    }

    @Override
    public int getHeight(Heightmap.Types heightmap, int x, int z) {
        return delegate.getHeight(heightmap, x, z);
    }

    @Override
    public int getSkyDarken() {
        return delegate.getSkyDarken();
    }

    @Override
    public BiomeManager getBiomeManager() {
        return delegate.getBiomeManager();
    }

    @Override
    public Holder<Biome> getUncachedNoiseBiome(int biomeX, int biomeY, int biomeZ) {
        return delegate.getUncachedNoiseBiome(biomeX, biomeY, biomeZ);
    }

    @Override
    public boolean isClientSide() {
        return delegate.isClientSide();
    }

    @Override
    public int getSeaLevel() {
        return delegate.getSeaLevel();
    }

    @Override
    public DimensionType dimensionType() {
        return delegate.dimensionType();
    }

    @Override
    public RegistryAccess registryAccess() {
        return delegate.registryAccess();
    }

    @Override
    public FeatureFlagSet enabledFeatures() {
        return delegate.enabledFeatures();
    }
}
