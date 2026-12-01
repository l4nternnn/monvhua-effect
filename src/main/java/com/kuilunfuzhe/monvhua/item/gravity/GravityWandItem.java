package com.kuilunfuzhe.monvhua.item.gravity;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

public class GravityWandItem extends Item {
    private static final String SILENCED_TAG = "Silenced";

    public GravityWandItem(Properties settings) {
        super(settings);
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!world.isClientSide && user instanceof ServerPlayer player) {
            if (isSilenced(player)) {
                return InteractionResult.FAIL;
            }
            InteractionResult surfaceResult = GravityMagic.useGravityWand(player, null);
            if (surfaceResult != InteractionResult.PASS) {
                return surfaceResult;
            }
            if (player.isShiftKeyDown()) {
                return GravityMagic.applySelfGravityForce(player) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
            }
            if (!GravityMagic.throwHeldBlocks(player)) {
                player.displayClientMessage(Component.literal("\u00a7c[重力] 请先按住控制键并用鼠标中键选中方块"), true);
                return InteractionResult.FAIL;
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level world = context.getLevel();
        Player user = context.getPlayer();
        if (context.getHand() != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!world.isClientSide && user instanceof ServerPlayer player) {
            if (isSilenced(player)) {
                return InteractionResult.FAIL;
            }
            BlockHitResult hit = new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), context.isInside());
            InteractionResult surfaceResult = GravityMagic.useGravityWand(player, hit);
            if (surfaceResult != InteractionResult.PASS) {
                return surfaceResult;
            }
            if (player.isShiftKeyDown()) {
                return GravityMagic.applySelfGravityForce(player) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
            }
            if (!GravityMagic.throwHeldBlocks(player)) {
                player.displayClientMessage(Component.literal("\u00a7c[重力] 请先按住控制键并用鼠标中键选中方块"), true);
                return InteractionResult.FAIL;
            }
            return InteractionResult.SUCCESS_SERVER;
        }
        return InteractionResult.SUCCESS;
    }

    private boolean isSilenced(ServerPlayer player) {
        if (!player.getTags().contains(SILENCED_TAG)) {
            return false;
        }
        player.displayClientMessage(Component.literal("\u00a7c你无法集中精神使用重力魔法"), true);
        return true;
    }
}
