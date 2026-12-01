package com.kuilunfuzhe.monvhua.features.dissolve.client;

import com.kuilunfuzhe.monvhua.features.dissolve.DissolveParticleTypes;
import com.kuilunfuzhe.monvhua.features.dissolve.DissolveConfig;
import com.kuilunfuzhe.monvhua.features.dissolve.client.particle.DissolvePixelParticle;
import com.kuilunfuzhe.monvhua.gui.CombinedConfigScreen;
import com.kuilunfuzhe.monvhua.mixin.PlayerEntityRenderStateAccessor;
import com.kuilunfuzhe.monvhua.network.dissolve.DissolvePackets;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class DissolveClientFeature {
    private static boolean initialized;

    private DissolveClientFeature() {
    }

    public static void initializeClient() {
        if (initialized) {
            return;
        }
        initialized = true;
        ParticleFactoryRegistry.getInstance().register(
                DissolveParticleTypes.DISSOLVE_PIXEL,
                DissolvePixelParticle.Factory::new
        );
        ClientTickEvents.END_CLIENT_TICK.register(DissolveClientController::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> DissolveClientController.clearAll());
        ClientPlayNetworking.registerGlobalReceiver(DissolvePackets.StartS2C.ID, (packet, context) ->
                context.client().execute(() -> DissolveClientController.start(packet)));
        ClientPlayNetworking.registerGlobalReceiver(DissolvePackets.StopS2C.ID, (packet, context) ->
                context.client().execute(() -> DissolveClientController.stop(packet.targetUuid())));
        ClientPlayNetworking.registerGlobalReceiver(DissolvePackets.FinishS2C.ID, (packet, context) ->
                context.client().execute(() -> DissolveClientController.stop(packet.targetUuid())));
        ClientPlayNetworking.registerGlobalReceiver(DissolvePackets.ConfigS2C.ID, (packet, context) ->
                context.client().execute(() -> {
                    DissolveConfig config = DissolveConfig.fromJson(packet.json());
                    DissolveConfig.syncInstance(config);
                    CombinedConfigScreen.receiveDissolveConfig(config);
                }));
    }

    public static void overrideSkinTexture(AbstractClientPlayer player, PlayerRenderState state) {
        if (player == null || state == null) {
            return;
        }
        if (DissolveClientController.shouldHideName(player.getUUID())) {
            state.nameTag = null;
            state.nameTagAttachment = null;
            state.customName = null;
        }
        PlayerSkin current = ((PlayerEntityRenderStateAccessor) state).getSkinTextures();
        if (current == null) {
            return;
        }
        ResourceLocation dissolveTexture = DissolveClientController.skinTexture(player, current.texture());
        if (dissolveTexture == null) {
            return;
        }
        ((PlayerEntityRenderStateAccessor) state).setSkinTextures(new PlayerSkin(
                dissolveTexture,
                current.textureUrl(),
                current.capeTexture(),
                current.elytraTexture(),
                current.model(),
                current.secure()
        ));
    }

    public static void renderEdge(PlayerRenderState state, PlayerModel model,
                                  PoseStack matrices, MultiBufferSource consumers, int light) {
        if (state == null || model == null) {
            return;
        }
        DissolveClientController.renderEdge(state, model, matrices, consumers, light);
    }
}
