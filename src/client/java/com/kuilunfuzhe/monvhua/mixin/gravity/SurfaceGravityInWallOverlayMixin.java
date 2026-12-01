package com.kuilunfuzhe.monvhua.mixin.gravity;

import com.kuilunfuzhe.monvhua.features.gravity.GravityMagic;
import com.kuilunfuzhe.monvhua.features.gravity.SurfaceGravityBasis;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ScreenEffectRenderer.class)
public abstract class SurfaceGravityInWallOverlayMixin {
    @Inject(method = "getViewBlockingState", at = @At("HEAD"), cancellable = true)
    private static void monvhua$getSurfaceGravityInWallBlockState(Player player, CallbackInfoReturnable<BlockState> cir) {
        Direction downDirection = GravityMagic.getSurfaceGravityDirection(player);
        if (downDirection == null || downDirection == Direction.DOWN) {
            return;
        }

        Vec3 eye = GravityMagic.getSurfaceEyePos(player, 1.0F);
        Vec3 look = GravityMagic.getSurfaceLook(player);
        Vec3 down = SurfaceGravityBasis.directionVector(downDirection);
        Vec3 right = down.cross(look);
        SurfaceGravityBasis.Basis basis = SurfaceGravityBasis.of(downDirection);
        if (right.lengthSqr() < 1.0E-8D) {
            right = basis.right();
        } else {
            right = right.normalize();
        }

        Vec3 up = right.cross(look);
        if (up.lengthSqr() < 1.0E-8D) {
            up = basis.up();
        } else {
            up = up.normalize();
        }

        Level world = player.level();
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();
        double radius = player.getBbWidth() * 0.4D;
        double verticalRadius = player.getScale() * 0.05D;
        for (int i = 0; i < 8; ++i) {
            double rightOffset = (((i >> 0) % 2) - 0.5D) * radius;
            double upOffset = (((i >> 1) % 2) - 0.5D) * verticalRadius;
            double forwardOffset = (((i >> 2) % 2) - 0.5D) * 0.1D;
            Vec3 sample = eye
                    .add(right.scale(rightOffset))
                    .add(up.scale(upOffset))
                    .add(look.scale(forwardOffset));
            mutable.set(sample.x, sample.y, sample.z);

            BlockState state = world.getBlockState(mutable);
            if (monvhua$blocksVisionForOverlay(state, world, mutable)) {
                cir.setReturnValue(state);
                return;
            }
        }

        cir.setReturnValue(null);
    }

    @Unique
    private static boolean monvhua$blocksVisionForOverlay(BlockState state, Level world, BlockPos pos) {
        return state.getRenderShape() != RenderShape.INVISIBLE && state.isViewBlocking(world, pos);
    }
}
