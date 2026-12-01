package com.kuilunfuzhe.monvhua.mixin.forensics;
import com.kuilunfuzhe.monvhua.features.forensics.blood.BloodTransferService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(CrafterBlock.class)
public abstract class BloodCrafterMixin {
    @Inject(method = "dispenseFrom", at = @At("HEAD"), cancellable = true)
    private void monvhua$preserveResidue(BlockState state, ServerLevel world, BlockPos pos, CallbackInfo ci) {
        if (world.getBlockEntity(pos) instanceof CrafterBlockEntity crafter)
            for (int i = 0; i < crafter.getContainerSize(); i++) if (BloodTransferService.stained(crafter.getItem(i))) { ci.cancel(); return; }
    }
}
