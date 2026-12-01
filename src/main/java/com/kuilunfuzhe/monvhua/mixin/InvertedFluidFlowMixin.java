package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

@Mixin(FlowingFluid.class)
public abstract class InvertedFluidFlowMixin extends Fluid {
    @Shadow
    public static BooleanProperty FALLING;

    @Shadow
    public abstract Fluid getFlowing();

    @Shadow
    public abstract FluidState getFlowing(int level, boolean falling);

    @Shadow
    public abstract FluidState getSource(boolean falling);

    @Shadow
    protected abstract boolean canConvertToSource(ServerLevel world);

    @Shadow
    protected abstract void spreadTo(LevelAccessor world, BlockPos pos, BlockState state, Direction direction, FluidState fluidState);

    @Shadow
    protected abstract FluidState getNewLiquid(ServerLevel world, BlockPos pos, BlockState state);

    @Shadow
    protected abstract int getDropOff(LevelReader world);

    @Shadow
    protected abstract int getSlopeFindDistance(LevelReader world);

    @Inject(method = "spread", at = @At("HEAD"), cancellable = true)
    private void monvhua$tryInvertedFlow(ServerLevel world, BlockPos pos, BlockState state, FluidState fluidState, CallbackInfo ci) {
        if (!monvhua$isInverted(world, pos)) {
            return;
        }

        ci.cancel();
        if (fluidState.isEmpty()) {
            return;
        }

        BlockPos upPos = pos.above();
        BlockState upState = world.getBlockState(upPos);
        FluidState upFluidState = upState.getFluidState();

        if (monvhua$canFlowThrough(world, pos, state, Direction.UP, upPos, upState, upFluidState)) {
            FluidState updatedState = this.getNewLiquid(world, upPos, upState);
            Fluid updatedFluid = updatedState.getType();
            if (upFluidState.canBeReplacedWith(world, upPos, updatedFluid, Direction.UP)
                    && monvhua$canFillWithFluid(world, upPos, upState, updatedFluid)) {
                this.spreadTo(world, upPos, upState, Direction.UP, updatedState);
                if (monvhua$countNeighboringSources(world, pos) >= 3) {
                    monvhua$flowToSidesInverted(world, pos, fluidState, state);
                }
                return;
            }
        }

        if (fluidState.isSource() || !monvhua$canFlowUpTo(world, pos, state, upPos, upState)) {
            monvhua$flowToSidesInverted(world, pos, fluidState, state);
        }
    }

    @Inject(method = "getNewLiquid", at = @At("HEAD"), cancellable = true)
    private void monvhua$getInvertedUpdatedState(ServerLevel world, BlockPos pos, BlockState state, CallbackInfoReturnable<FluidState> cir) {
        if (!monvhua$isInverted(world, pos)) {
            return;
        }

        int maxNeighborLevel = 0;
        int stillNeighborCount = 0;
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();

        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos neighborPos = mutable.setWithOffset(pos, direction);
            BlockState neighborState = world.getBlockState(neighborPos);
            FluidState neighborFluidState = neighborState.getFluidState();
            if (!neighborFluidState.getType().isSame(this)) {
                continue;
            }
            if (monvhua$receivesFlow(direction, world, pos, state, neighborPos, neighborState)) {
                if (neighborFluidState.isSource()) {
                    stillNeighborCount++;
                }
                maxNeighborLevel = Math.max(maxNeighborLevel, neighborFluidState.getAmount());
            }
        }

        if (stillNeighborCount >= 2 && this.canConvertToSource(world)) {
            BlockState gravityBlockedState = world.getBlockState(mutable.setWithOffset(pos, Direction.UP));
            FluidState gravityBlockedFluidState = gravityBlockedState.getFluidState();
            if (gravityBlockedState.isSolid() || monvhua$isMatchingAndStill(gravityBlockedFluidState)) {
                cir.setReturnValue(this.getSource(false));
                return;
            }
        }

        BlockPos belowPos = mutable.setWithOffset(pos, Direction.DOWN);
        BlockState belowState = world.getBlockState(belowPos);
        FluidState belowFluidState = belowState.getFluidState();
        if (!belowFluidState.isEmpty()
                && belowFluidState.getType().isSame(this)
                && monvhua$receivesFlow(Direction.DOWN, world, pos, state, belowPos, belowState)) {
            cir.setReturnValue(this.getFlowing(8, true));
            return;
        }

        int nextLevel = maxNeighborLevel - this.getDropOff(world);
        cir.setReturnValue(nextLevel <= 0 ? Fluids.EMPTY.defaultFluidState() : this.getFlowing(nextLevel, false));
    }

    @Inject(method = "getFlow", at = @At("RETURN"), cancellable = true)
    private void monvhua$invertFluidVelocity(BlockGetter world, BlockPos pos, FluidState state, CallbackInfoReturnable<Vec3> cir) {
        if (!monvhua$isInverted(world, pos)) {
            return;
        }

        Vec3 velocity = cir.getReturnValue();
        cir.setReturnValue(new Vec3(velocity.x, -velocity.y, velocity.z));
    }

    @Inject(method = "getHeight(Lnet/minecraft/world/level/material/FluidState;Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)F",
            at = @At("HEAD"), cancellable = true)
    private void monvhua$getInvertedHeight(FluidState state, BlockGetter world, BlockPos pos, CallbackInfoReturnable<Float> cir) {
        if (!monvhua$isInverted(world, pos)) {
            return;
        }

        FluidState belowState = world.getFluidState(pos.below());
        cir.setReturnValue(state.getType().isSame(belowState.getType()) ? 1.0F : state.getOwnHeight());
    }

    @Inject(method = "getShape", at = @At("HEAD"), cancellable = true)
    private void monvhua$getInvertedShape(FluidState state, BlockGetter world, BlockPos pos, CallbackInfoReturnable<VoxelShape> cir) {
        if (!monvhua$isInverted(world, pos)) {
            return;
        }

        float height = Math.clamp(state.getHeight(world, pos), 0.0F, 1.0F);
        cir.setReturnValue(height >= 1.0F ? Shapes.block() : Shapes.box(0.0D, 1.0D - height, 0.0D, 1.0D, 1.0D, 1.0D));
    }

    private void monvhua$flowToSidesInverted(ServerLevel world, BlockPos pos, FluidState fluidState, BlockState blockState) {
        int nextLevel = fluidState.getAmount() - this.getDropOff(world);
        if (fluidState.getValue(FALLING)) {
            nextLevel = 7;
        }
        if (nextLevel <= 0) {
            return;
        }

        Map<Direction, FluidState> spread = monvhua$getSpreadInverted(world, pos, blockState);
        for (Map.Entry<Direction, FluidState> entry : spread.entrySet()) {
            Direction direction = entry.getKey();
            BlockPos targetPos = pos.relative(direction);
            this.spreadTo(world, targetPos, world.getBlockState(targetPos), direction, entry.getValue());
        }
    }

    private Map<Direction, FluidState> monvhua$getSpreadInverted(ServerLevel world, BlockPos pos, BlockState state) {
        int minDistance = 1000;
        Map<Direction, FluidState> spread = new EnumMap<>(Direction.class);
        Map<BlockPos, BlockState> stateCache = new HashMap<>();
        Map<BlockPos, Boolean> upFlowCache = new HashMap<>();

        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos targetPos = pos.relative(direction);
            BlockState targetState = world.getBlockState(targetPos);
            FluidState targetFluidState = targetState.getFluidState();
            if (!monvhua$canFlowThrough(world, pos, state, direction, targetPos, targetState, targetFluidState)) {
                continue;
            }

            FluidState updatedState = this.getNewLiquid(world, targetPos, targetState);
            Fluid updatedFluid = updatedState.getType();
            if (!monvhua$canFillWithFluid(world, targetPos, targetState, updatedFluid)) {
                continue;
            }

            int distance = monvhua$canFlowUpTo(world, targetPos, targetState, stateCache, upFlowCache)
                    ? 0
                    : monvhua$getMinFlowUpDistance(world, targetPos, 1, direction.getOpposite(), targetState, stateCache, upFlowCache);
            if (distance < minDistance) {
                spread.clear();
            }
            if (distance <= minDistance
                    && targetFluidState.canBeReplacedWith(world, targetPos, updatedFluid, direction)) {
                spread.put(direction, updatedState);
                minDistance = distance;
            }
        }

        return spread;
    }

    private int monvhua$getMinFlowUpDistance(LevelReader world, BlockPos pos, int distance, Direction flowDirection, BlockState state,
                                            Map<BlockPos, BlockState> stateCache, Map<BlockPos, Boolean> upFlowCache) {
        int minDistance = 1000;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (direction == flowDirection) {
                continue;
            }

            BlockPos targetPos = pos.relative(direction);
            BlockState targetState = monvhua$getCachedBlockState(world, targetPos, stateCache);
            FluidState targetFluidState = targetState.getFluidState();
            if (!monvhua$canFlowThrough(world, this.getFlowing(), pos, state, direction, targetPos, targetState, targetFluidState)) {
                continue;
            }
            if (monvhua$canFlowUpTo(world, targetPos, targetState, stateCache, upFlowCache)) {
                return distance;
            }
            if (distance >= this.getSlopeFindDistance(world)) {
                continue;
            }

            int targetDistance = monvhua$getMinFlowUpDistance(world, targetPos, distance + 1, direction.getOpposite(),
                    targetState, stateCache, upFlowCache);
            if (targetDistance < minDistance) {
                minDistance = targetDistance;
            }
        }
        return minDistance;
    }

    private boolean monvhua$canFlowUpTo(BlockGetter world, BlockPos pos, BlockState state, BlockPos upPos, BlockState upState) {
        if (!monvhua$receivesFlow(Direction.UP, world, pos, state, upPos, upState)) {
            return false;
        }
        if (upState.getFluidState().getType().isSame(this)) {
            return true;
        }
        return monvhua$canFill(world, upPos, upState, this.getFlowing());
    }

    private boolean monvhua$canFlowUpTo(LevelReader world, BlockPos pos, BlockState state,
                                       Map<BlockPos, BlockState> stateCache, Map<BlockPos, Boolean> upFlowCache) {
        BlockPos key = pos.immutable();
        Boolean cached = upFlowCache.get(key);
        if (cached != null) {
            return cached;
        }

        BlockPos upPos = pos.above();
        BlockState upState = monvhua$getCachedBlockState(world, upPos, stateCache);
        boolean result = monvhua$canFlowUpTo(world, pos, state, upPos, upState);
        upFlowCache.put(key, result);
        return result;
    }

    private boolean monvhua$canFlowThrough(BlockGetter world, BlockPos pos, BlockState state, Direction direction,
                                          BlockPos targetPos, BlockState targetState, FluidState targetFluidState) {
        return !monvhua$isMatchingAndStill(targetFluidState)
                && monvhua$canFill(targetState)
                && monvhua$receivesFlow(direction, world, pos, state, targetPos, targetState);
    }

    private boolean monvhua$canFlowThrough(BlockGetter world, Fluid fluid, BlockPos pos, BlockState state, Direction direction,
                                          BlockPos targetPos, BlockState targetState, FluidState targetFluidState) {
        return monvhua$canFlowThrough(world, pos, state, direction, targetPos, targetState, targetFluidState)
                && monvhua$canFillWithFluid(world, targetPos, targetState, fluid);
    }

    private int monvhua$countNeighboringSources(LevelReader world, BlockPos pos) {
        int count = 0;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (world.getFluidState(pos.relative(direction)).isSource()) {
                count++;
            }
        }
        return count;
    }

    private boolean monvhua$isMatchingAndStill(FluidState fluidState) {
        return fluidState.getType().isSame(this) && fluidState.isSource();
    }

    private static BlockState monvhua$getCachedBlockState(BlockGetter world, BlockPos pos, Map<BlockPos, BlockState> cache) {
        BlockPos key = pos.immutable();
        return cache.computeIfAbsent(key, world::getBlockState);
    }

    private static boolean monvhua$receivesFlow(Direction direction, BlockGetter world, BlockPos pos, BlockState state,
                                               BlockPos targetPos, BlockState targetState) {
        VoxelShape targetShape = targetState.getCollisionShape(world, targetPos);
        if (targetShape == Shapes.block()) {
            return false;
        }

        VoxelShape sourceShape = state.getCollisionShape(world, pos);
        if (sourceShape == Shapes.block()) {
            return false;
        }
        if (sourceShape == Shapes.empty() && targetShape == Shapes.empty()) {
            return true;
        }
        return !Shapes.mergedFaceOccludes(sourceShape, targetShape, direction);
    }

    private static boolean monvhua$canFill(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof LiquidBlockContainer) {
            return true;
        }
        if (state.blocksMotion()) {
            return false;
        }
        return !(block instanceof DoorBlock)
                && !state.is(BlockTags.SIGNS)
                && !state.is(Blocks.LADDER)
                && !state.is(Blocks.SUGAR_CANE)
                && !state.is(Blocks.BUBBLE_COLUMN)
                && !state.is(Blocks.NETHER_PORTAL)
                && !state.is(Blocks.END_PORTAL)
                && !state.is(Blocks.END_GATEWAY)
                && !state.is(Blocks.STRUCTURE_VOID);
    }

    private static boolean monvhua$canFill(BlockGetter world, BlockPos pos, BlockState state, Fluid fluid) {
        return monvhua$canFill(state) && monvhua$canFillWithFluid(world, pos, state, fluid);
    }

    private static boolean monvhua$canFillWithFluid(BlockGetter world, BlockPos pos, BlockState state, Fluid fluid) {
        Block block = state.getBlock();
        if (block instanceof LiquidBlockContainer fluidFillable) {
            return fluidFillable.canPlaceLiquid(null, world, pos, state, fluid);
        }
        return true;
    }

    private static boolean monvhua$isInverted(BlockGetter world, BlockPos pos) {
        return world instanceof Level realWorld
                && GravityMagic.isInInvertedArea(realWorld.dimension(), pos.getCenter());
    }
}
