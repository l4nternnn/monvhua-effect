package com.kuilunfuzhe.monvhua.mixin.possession;

import com.kuilunfuzhe.monvhua.features.possession.PossessionManager;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class PossessionNetworkInputMixin {
    @Shadow
    public ServerPlayer player;

    @Inject(method = "handlePlayerInput", at = @At("HEAD"), cancellable = true)
    private void monvhua$blockPossessedPlayerInput(ServerboundPlayerInputPacket packet, CallbackInfo ci) {
        cancelPossessedInput(ci);
    }

    @Inject(method = "handleMovePlayer", at = @At("HEAD"), cancellable = true)
    private void monvhua$blockPossessedPlayerMove(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        cancelPossessedInput(ci);
    }

    @Inject(method = "handleSetCarriedItem", at = @At("HEAD"), cancellable = true)
    private void monvhua$blockPossessedSelectedSlot(ServerboundSetCarriedItemPacket packet, CallbackInfo ci) {
        cancelPossessedInput(ci);
    }

    @Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
    private void monvhua$blockPossessedPlayerAction(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        cancelPossessedInput(ci);
    }

    @Inject(method = "handleInteract", at = @At("HEAD"), cancellable = true)
    private void monvhua$blockPossessedEntityInteract(ServerboundInteractPacket packet, CallbackInfo ci) {
        cancelPossessedInput(ci);
    }

    @Inject(method = "handleUseItemOn", at = @At("HEAD"), cancellable = true)
    private void monvhua$blockPossessedBlockInteract(ServerboundUseItemOnPacket packet, CallbackInfo ci) {
        cancelPossessedInput(ci);
    }

    @Inject(method = "handleUseItem", at = @At("HEAD"), cancellable = true)
    private void monvhua$blockPossessedItemInteract(ServerboundUseItemPacket packet, CallbackInfo ci) {
        cancelPossessedInput(ci);
    }

    @Inject(method = "handlePlayerCommand", at = @At("HEAD"), cancellable = true)
    private void monvhua$blockPossessedClientCommand(ServerboundPlayerCommandPacket packet, CallbackInfo ci) {
        cancelPossessedInput(ci);
    }

    private void cancelPossessedInput(CallbackInfo ci) {
        if (PossessionManager.isTarget(player) || PossessionManager.isController(player)) {
            ci.cancel();
        }
    }
}
