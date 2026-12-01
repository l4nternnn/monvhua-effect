package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockItem.class)
public abstract class InvertedWallMountedBlockItemMixin {
    @Inject(method = "getPlacementState", at = @At("RETURN"), cancellable = true)
    private void monvhua$flipInvertedWallMountedPlacement(BlockPlaceContext context, CallbackInfoReturnable<BlockState> cir) {
        BlockState state = cir.getReturnValue();
        Level world = context.getLevel();
        if (state == null
                || !(state.getBlock() instanceof FaceAttachedHorizontalDirectionalBlock)
                || !state.hasProperty(BlockStateProperties.ATTACH_FACE)
                || !GravityMagic.isInInvertedArea(world.dimension(), context.getClickedPos().getCenter())) {
            return;
        }

        AttachFace face = state.getValue(BlockStateProperties.ATTACH_FACE);
        if (face == AttachFace.FLOOR) {
            cir.setReturnValue(state.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.CEILING));
        } else if (face == AttachFace.CEILING) {
            cir.setReturnValue(state.setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR));
        }
    }
}
