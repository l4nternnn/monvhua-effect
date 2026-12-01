package com.kuilunfuzhe.monvhua.features.daynight.mixin;

import com.kuilunfuzhe.monvhua.features.daynight.DayNightFeature;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Only replaces the daylight increment; world age and scheduled events stay vanilla. */
@Mixin(ServerLevel.class)
public abstract class DayNightServerWorldMixin {
    @ModifyArg(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;setDayTime(J)V"), index = 0)
    private long monvhua$sleepTime(long proposed) {
        return DayNightFeature.sleepTime((ServerLevel) (Object) this, proposed);
    }
    @ModifyArg(method = "tickTime", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;setDayTime(J)V"), index = 0)
    private long monvhua$dayNightTime(long vanilla) {
        return DayNightFeature.nextTime((ServerLevel) (Object) this, vanilla);
    }
}
