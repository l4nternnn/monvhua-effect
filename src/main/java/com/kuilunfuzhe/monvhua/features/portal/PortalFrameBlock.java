package com.kuilunfuzhe.monvhua.features.portal;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class PortalFrameBlock extends Block {
    public PortalFrameBlock(BlockBehaviour.Properties settings) {
        super(settings);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(PortalFrameBlock::new);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        if (world.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (world instanceof ServerLevel serverWorld) {
            return PortalManager.tryCreateAt(serverWorld, pos, player, hit.getDirection()) ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel world, BlockPos pos, boolean moved) {
        if (!moved) {
            PortalManager.onFrameRemoved(world, pos);
        }
        super.affectNeighborsAfterRemoval(state, world, pos, moved);
    }
}
