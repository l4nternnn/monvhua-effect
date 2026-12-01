package com.kuilunfuzhe.monvhua.mixin.forensics;
import com.kuilunfuzhe.monvhua.features.forensics.Forensics;
import com.kuilunfuzhe.monvhua.features.forensics.physics.DeathMotionContext;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LivingEntity.class)
public abstract class DeathMotionMixin {
    @WrapMethod(method="hurtServer")
    private boolean monvhua$motionScope(ServerLevel world,DamageSource source,float amount,Operation<Boolean> original) {
        if((Object)this instanceof ServerPlayer player&&Forensics.enabled(player)) {
            try(var scope=DeathMotionContext.begin(player,source)){return original.call(world,source,amount);}
        }
        return original.call(world,source,amount);
    }
}
