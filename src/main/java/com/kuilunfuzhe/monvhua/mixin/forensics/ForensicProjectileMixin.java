package com.kuilunfuzhe.monvhua.mixin.forensics;

import com.kuilunfuzhe.monvhua.features.forensics.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Projectile.class)
public abstract class ForensicProjectileMixin implements ProjectileEvidence {
    @Unique private CompoundTag monvhua$evidence = new CompoundTag();
    @Unique private net.minecraft.world.phys.Vec3 monvhua$collisionVelocity;
    @Inject(method = "onHit", at = @At("HEAD"))
    private void monvhua$beforeCollision(net.minecraft.world.phys.HitResult hit, CallbackInfo ci) {
        monvhua$collisionVelocity = ((Projectile) (Object) this).getDeltaMovement();
    }
    @Inject(method = "onHit", at = @At("RETURN"))
    private void monvhua$afterCollision(net.minecraft.world.phys.HitResult hit, CallbackInfo ci) { monvhua$collisionVelocity = null; }
    @Override public net.minecraft.world.phys.Vec3 monvhua$impactVelocity() {
        return monvhua$collisionVelocity == null ? ((Projectile) (Object) this).getDeltaMovement() : monvhua$collisionVelocity;
    }
    @Inject(method = "tick", at = @At("HEAD"))
    private void monvhua$capture(CallbackInfo ci) { monvhua$getEvidence(); }
    @Override public CompoundTag monvhua$getEvidence() {
        if (!monvhua$evidence.isEmpty()) return monvhua$evidence;
        Projectile self = (Projectile) (Object) this;
        if (self.level().isClientSide) return monvhua$evidence;
        monvhua$evidence.putString("attack_id", self.getUUID().toString());
        if (self instanceof AbstractArrow arrow && arrow.getWeaponItem() != null) {
            var stack = arrow.getWeaponItem();
            monvhua$evidence.putString("weapon", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            var selected = WeaponProfiles.select(stack, "projectile");
            if (selected != null) {
                monvhua$evidence.putString("profile", selected.profile()); monvhua$evidence.putString("mode", selected.mode());
                ListTag list = new ListTag();
                for (var component : selected.definition().components()) {
                    CompoundTag c = new CompoundTag(); c.putString("kind", component.kind()); c.putDouble("weight", component.weight()); list.add(c);
                }
                monvhua$evidence.put("components", list);
                monvhua$evidence.putBoolean("external_bleeding", selected.definition().externalBleeding());
                monvhua$evidence.putDouble("bleeding_factor", selected.definition().bleedingFactor());
            }
        }
        return monvhua$evidence;
    }
    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void monvhua$write(ValueOutput view, CallbackInfo ci) { view.store("monvhua_forensics", CompoundTag.CODEC, monvhua$getEvidence()); }
    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void monvhua$read(ValueInput view, CallbackInfo ci) { monvhua$evidence = view.read("monvhua_forensics", CompoundTag.CODEC).orElseGet(CompoundTag::new); }
}
