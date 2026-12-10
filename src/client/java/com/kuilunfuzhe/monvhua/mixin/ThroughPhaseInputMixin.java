package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.features.through.ThroughClientManager;
import com.kuilunfuzhe.monvhua.features.evil_eyes.watch.CameraWatchClientHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import com.kuilunfuzhe.monvhua.features.paint.PaintOverlayClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class ThroughPhaseInputMixin extends ClientInput {

    @Inject(method = "tick", at = @At("TAIL"))
    private void monvhua$lockSecrecyPhaseInput(CallbackInfo ci) {
        if (CameraWatchClientHandler.isWallEyeActive()) {
            this.keyPresses = Input.EMPTY;
            this.moveVector = Vec2.ZERO;
            return;
        }
        if (PaintOverlayClient.isPaintEditorActive(Minecraft.getInstance())) {
            this.keyPresses = new Input(
                    false,
                    false,
                    this.keyPresses.left(),
                    this.keyPresses.right(),
                    this.keyPresses.jump(),
                    this.keyPresses.shift(),
                    false
            );
            this.moveVector = new Vec2(this.moveVector.x, 0.0F);
            return;
        }
        if (!ThroughClientManager.isPhaseLocked()) {
            return;
        }
        boolean phaseStalled = ThroughClientManager.isPhaseStalled();
        this.keyPresses = new Input(
                !phaseStalled && this.keyPresses.forward(),
                !phaseStalled && this.keyPresses.backward(),
                false,
                false,
                false,
                !phaseStalled && this.keyPresses.shift(),
                !phaseStalled && this.keyPresses.sprint()
        );
        float phaseMovement = (float) (this.moveVector.y * ThroughClientManager.getPhaseInputMultiplier());
        this.moveVector = phaseStalled ? Vec2.ZERO : new Vec2(0.0F, phaseMovement);
        ThroughClientManager.stopMotionWhenPhaseMovementStops();
    }

}
