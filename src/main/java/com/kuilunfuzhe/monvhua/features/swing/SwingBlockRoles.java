package com.kuilunfuzhe.monvhua.features.swing;

import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Shared role predicates for geometry-based swing assembly. */
public final class SwingBlockRoles {
    private SwingBlockRoles() {}
    public static boolean rope(BlockState state) {
        return primaryRope(state) || state.getBlock() instanceof FenceBlock
                || state.is(Blocks.IRON_BARS);
    }
    public static boolean primaryRope(BlockState state) { return state.is(Blocks.CHAIN) && state.getValue(ChainBlock.AXIS) == net.minecraft.core.Direction.Axis.Y; }
    public static boolean seat(BlockState state) {
        Block block = state.getBlock();
        return (block instanceof TrapDoorBlock && !state.getValue(TrapDoorBlock.OPEN)) || block instanceof SlabBlock || block instanceof StairBlock
                || block instanceof CarpetBlock || state.is(BlockTags.PLANKS);
    }
    public static boolean backrest(BlockState state) {
        return seat(state) || state.getBlock() instanceof TrapDoorBlock || state.getBlock() instanceof FenceBlock;
    }
}
