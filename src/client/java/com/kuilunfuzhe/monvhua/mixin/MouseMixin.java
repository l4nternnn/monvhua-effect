package com.kuilunfuzhe.monvhua.mixin;

import com.kuilunfuzhe.monvhua.client.imitate.AreaSelectClientManager;
import com.kuilunfuzhe.monvhua.features.evil_eyes.watch.CameraWatchClientHandler;
import com.kuilunfuzhe.monvhua.features.gravity.GravityClient;
import com.kuilunfuzhe.monvhua.event.KeyBindingHandler;
import com.kuilunfuzhe.monvhua.network.hold_hands.HoldHandsInteractC2SPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import com.kuilunfuzhe.monvhua.network.SafeClientNetworking;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
@SuppressWarnings("unused")
public abstract class MouseMixin {

    @Redirect(method = "turnPlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void monvhua$turnWallEye(LocalPlayer player, double dx, double dy) {
        if (!CameraWatchClientHandler.turnWallEye(dx, dy)) player.turn(dx, dy);
    }

    @Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
    private void onMouseButton(long window, int button, int action, int mods, CallbackInfo ci) {
        if (action == GLFW.GLFW_PRESS && monvhua$isHoldHandsButton(button) && monvhua$handleHoldHandsMiddleClick()) {
            ci.cancel();
            return;
        }
        if (action == 1 && GravityClient.onMouseClicked(button, mods)) {
            ci.cancel();
            return;
        }
        if (action == 1 && AreaSelectClientManager.onMouseClicked(button)) {
            ci.cancel();
        }
    }

    private boolean monvhua$handleHoldHandsMiddleClick() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || (!client.player.isShiftKeyDown() && !client.options.keyShift.isDown())) {
            return false;
        }
        if (!(client.hitResult instanceof EntityHitResult hitResult) || hitResult.getType() != HitResult.Type.ENTITY) {
            return false;
        }
        if (!(hitResult.getEntity() instanceof Player) || hitResult.getEntity() == client.player) {
            return false;
        }
        SafeClientNetworking.send(new HoldHandsInteractC2SPacket(hitResult.getEntity().getId()));
        return true;
    }

    private boolean monvhua$isHoldHandsButton(int button) {
        return KeyBindingHandler.holdHandsKey != null
                ? KeyBindingHandler.holdHandsKey.matchesMouse(button)
                : button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE;
    }
}
