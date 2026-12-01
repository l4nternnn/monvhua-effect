package com.kuilunfuzhe.monvhua.features.possession;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class PossessionItem extends Item {
    private static final String SILENCED_TAG = "Silenced";

    public PossessionItem(Properties settings) {
        super(settings);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player user, LivingEntity entity, InteractionHand hand) {
        if (user.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(user instanceof ServerPlayer controller) || !(entity instanceof ServerPlayer target)) {
            return InteractionResult.PASS;
        }
        if (controller.getTags().contains(SILENCED_TAG)) {
            controller.displayClientMessage(Component.literal("Cannot focus while silenced."), true);
            return InteractionResult.FAIL;
        }
        PossessionManager.start(controller, target, hand);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (!world.isClientSide() && user instanceof ServerPlayer controller) {
            if (PossessionManager.isController(controller) || user.isShiftKeyDown()) {
                PossessionManager.stopByController(controller, controller.getServer());
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }
}
