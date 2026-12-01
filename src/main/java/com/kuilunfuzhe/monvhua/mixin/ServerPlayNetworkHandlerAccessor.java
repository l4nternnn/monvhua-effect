package com.kuilunfuzhe.monvhua.mixin;

import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exposes vanilla's unconfirmed client teleport state to server-side constraints. */
@Mixin(ServerGamePacketListenerImpl.class)
public interface ServerPlayNetworkHandlerAccessor {
    @Accessor("awaitingPositionFromClient")
    Vec3 monvhua$getRequestedTeleportPos();

    @Accessor("awaitingTeleport")
    int monvhua$getRequestedTeleportId();
}
