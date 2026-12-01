package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.swing.SwingEntity;
import com.kuilunfuzhe.monvhua.features.swing.SwingSpatialIndex;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = GameRenderer.class, priority = 800)
public abstract class SwingCrosshairTargetMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "pick(F)V", at = @At("RETURN"))
    private void monvhua$targetSwingSeat(float tickProgress, CallbackInfo ci) {
        if (minecraft.player == null || minecraft.level == null) return;
        Vec3 start = minecraft.player.getEyePosition();
        double reach = minecraft.player.entityInteractionRange();
        Vec3 end = start.add(minecraft.player.getViewVector(tickProgress).scale(reach));
        // Vanilla may select the large broad-phase box, including empty space between chains.
        if (minecraft.hitResult instanceof EntityHitResult old && old.getEntity() instanceof SwingEntity) {
            minecraft.hitResult = minecraft.player.pick(minecraft.player.blockInteractionRange(), tickProgress, false);
            minecraft.crosshairPickEntity = null;
            double maxDistance = Math.min(reach * reach, start.distanceToSqr(minecraft.hitResult.getLocation()));
            var other = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(minecraft.player, start, end,
                    new AABB(start, end).inflate(1), entity -> !(entity instanceof SwingEntity) && entity.isPickable() && !entity.isSpectator(), maxDistance);
            if (other != null) {
                minecraft.hitResult = other;
                minecraft.crosshairPickEntity = other.getEntity();
            }
        }
        SwingEntity selected = null;
        Vec3 selectedHit = null;
        double best = Double.POSITIVE_INFINITY;
        for (SwingEntity swing : SwingSpatialIndex.find(minecraft.level, new AABB(start, end).inflate(0.5))) {
            var hit = swing.raycastStructure(start, end, tickProgress);
            if (hit.isEmpty()) continue;
            double distance = start.distanceToSqr(hit.get().worldPoint());
            if (distance < best) {
                selected = swing;
                selectedHit = hit.get().worldPoint();
                best = distance;
            }
        }
        if (selected == null) return;
        boolean replacingSameSwing = minecraft.hitResult instanceof EntityHitResult entityHit
                && entityHit.getEntity() == selected;
        if (!replacingSameSwing && minecraft.hitResult != null
                && minecraft.hitResult.getLocation() != null
                && start.distanceToSqr(minecraft.hitResult.getLocation()) + 1.0e-6 < best) return;
        minecraft.hitResult = new EntityHitResult(selected, selectedHit);
        minecraft.crosshairPickEntity = selected;
    }
}
