package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(BucketItem.class)
public abstract class InvertedBucketItemRaycastMixin {
    @Redirect(
            method = "use",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/BucketItem;getPlayerPOVHitResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/ClipContext$Fluid;)Lnet/minecraft/world/phys/BlockHitResult;"
            )
    )
    private BlockHitResult monvhua$raycastFromInvertedEye(Level world, Player player, ClipContext.Fluid fluidHandling) {
        if (!GravityMagic.isInInvertedArea(player)) {
            return monvhua$raycast(world, player, player.getEyePosition(), fluidHandling);
        }

        Vec3 start = new Vec3(
                player.getX(),
                player.getY() + player.getBbHeight() - player.getEyeHeight(player.getPose()),
                player.getZ()
        );
        return monvhua$raycast(world, player, start, fluidHandling);
    }

    private static BlockHitResult monvhua$raycast(Level world, Player player, Vec3 start, ClipContext.Fluid fluidHandling) {
        Vec3 end = start.add(player.calculateViewVector(player.getXRot(), player.getYRot()).scale(player.blockInteractionRange()));
        return world.clip(new ClipContext(
                start,
                end,
                ClipContext.Block.OUTLINE,
                fluidHandling,
                player
        ));
    }
}
