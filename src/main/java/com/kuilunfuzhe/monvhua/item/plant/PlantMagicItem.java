package com.kuilunfuzhe.monvhua.item.plant;

import com.kuilunfuzhe.monvhua.features.plant.PlantMagic;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class PlantMagicItem extends Item {
    private static final int COBWEB_HEIGHT = 3;

    public PlantMagicItem(Properties settings) {
        super(settings);
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (!user.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (world.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (user instanceof ServerPlayer player && PlantMagic.startLeafPull(player)) {
            int cooldownTicks = PlantMagic.getCooldownTicks(player);
            if (cooldownTicks > 0) {
                player.getCooldowns().addCooldown(user.getItemInHand(hand), cooldownTicks);
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        return InteractionResult.FAIL;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level world = context.getLevel();
        Player player = context.getPlayer();
        if (player != null && player.isShiftKeyDown()) {
            if (world.isClientSide) {
                return InteractionResult.SUCCESS;
            }
            if (player instanceof ServerPlayer serverPlayer && PlantMagic.startLeafPull(serverPlayer)) {
                int cooldownTicks = PlantMagic.getCooldownTicks(serverPlayer);
                if (cooldownTicks > 0) {
                    serverPlayer.getCooldowns().addCooldown(context.getItemInHand(), cooldownTicks);
                }
                return InteractionResult.SUCCESS_SERVER;
            }
            return InteractionResult.FAIL;
        }

        if (!(world instanceof ServerLevel serverWorld)) {
            return InteractionResult.SUCCESS;
        }

        BlockPos base = context.getClickedPos();
        BlockState targetState = serverWorld.getBlockState(base);
        if (!targetState.canBeReplaced()) {
            base = base.relative(context.getClickedFace());
        }

        int placed = 0;
        for (int i = 0; i < COBWEB_HEIGHT; i++) {
            BlockPos pos = base.above(i);
            if (pos.getY() < serverWorld.getMinY() || pos.getY() >= serverWorld.getMaxY()) {
                continue;
            }
            if (serverWorld.getBlockState(pos).canBeReplaced()) {
                serverWorld.setBlock(pos, Blocks.COBWEB.defaultBlockState(), Block.UPDATE_ALL);
                placed++;
            }
        }

        if (placed > 0) {
            serverWorld.playSound(null, base, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 0.8F, 0.65F);
            if (player != null) {
                player.getCooldowns().addCooldown(this.getDefaultInstance(), 12);
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        return InteractionResult.FAIL;
    }
}
