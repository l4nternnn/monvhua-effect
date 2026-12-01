package com.kuilunfuzhe.monvhua.features.daynight.mixin;

import com.kuilunfuzhe.monvhua.features.daynight.DayNightClientState;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ClientLevel.class)
public abstract class DayNightClientWorldMixin {
    @ModifyArg(method = "tickTime", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientLevel$ClientLevelData;setDayTime(J)V"), index = 0)
    private long monvhua$predictDayNight(long vanilla) {
        return DayNightClientState.nextTime((ClientLevel) (Object) this, vanilla);
    }
}
