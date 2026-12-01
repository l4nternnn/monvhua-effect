package com.kuilunfuzhe.monvhua.features.dissolve.client;

import com.kuilunfuzhe.monvhua.features.dissolve.DissolveProfile;
import com.kuilunfuzhe.monvhua.network.dissolve.DissolvePackets;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

final class DissolveClientController {
    private static final Map<UUID, ClientDissolveState> STATES = new ConcurrentHashMap<>();
    private static final Map<Integer, UUID> ENTITY_TO_UUID = new ConcurrentHashMap<>();

    private DissolveClientController() {
    }

    static void start(DissolvePackets.StartS2C packet) {
        stop(packet.targetUuid());
        ClientDissolveState state = new ClientDissolveState(
                packet.targetUuid(),
                packet.entityId(),
                packet.elapsedTicks(),
                packet.seed(),
                packet.profile(),
                new DissolveTextureController(packet.targetUuid())
        );
        STATES.put(packet.targetUuid(), state);
        ENTITY_TO_UUID.put(packet.entityId(), packet.targetUuid());
    }

    static void stop(UUID targetUuid) {
        ClientDissolveState removed = STATES.remove(targetUuid);
        if (removed != null) {
            ENTITY_TO_UUID.remove(removed.entityId());
            removed.textureController().destroy();
        }
    }

    static void clearAll() {
        for (ClientDissolveState state : new ArrayList<>(STATES.values())) {
            state.textureController().destroy();
        }
        STATES.clear();
        ENTITY_TO_UUID.clear();
    }

    static void tick(Minecraft client) {
        if (client == null || STATES.isEmpty()) {
            return;
        }
        if (client.level == null) {
            clearAll();
            return;
        }
        for (ClientDissolveState state : new ArrayList<>(STATES.values())) {
            state.incrementElapsed();
            Entity entity = client.level.getEntity(state.entityId());
            if (entity instanceof Player player) {
                DissolvePixelParticleEmitter.tick(client, player, state);
                DissolveParticleEmitter.tick(client, player, state);
            }
            if (state.elapsedTicks() > state.profile().durationTicks() + 80) {
                stop(state.targetUuid());
            }
        }
    }

    static ResourceLocation skinTexture(AbstractClientPlayer player, ResourceLocation currentTexture) {
        ClientDissolveState state = STATES.get(player.getUUID());
        if (state == null) {
            return null;
        }
        ENTITY_TO_UUID.put(player.getId(), player.getUUID());
        state.setEntityId(player.getId());
        if (!state.textureController().ensureBase(currentTexture)) {
            return null;
        }
        state.textureController().update(state.elapsedTicks(), state.profile(), state.seed());
        return state.textureController().skinTextureId();
    }

    static boolean shouldHideName(UUID targetUuid) {
        ClientDissolveState state = STATES.get(targetUuid);
        return state != null && state.profile().hideNameTag();
    }

    static void renderEdge(PlayerRenderState renderState, PlayerModel model,
                           PoseStack matrices, MultiBufferSource consumers, int light) {
        UUID uuid = ENTITY_TO_UUID.get(renderState.id);
        if (uuid == null) {
            return;
        }
        ClientDissolveState state = STATES.get(uuid);
        if (state == null || state.textureController().edgeTextureId() == null) {
            return;
        }
        DissolvePlayerRenderLayer.render(model, matrices, consumers, light, state.textureController().edgeTextureId());
    }

    static final class ClientDissolveState {
        private final UUID targetUuid;
        private int entityId;
        private int elapsedTicks;
        private final long seed;
        private final DissolveProfile profile;
        private final DissolveTextureController textureController;

        ClientDissolveState(UUID targetUuid, int entityId, int elapsedTicks, long seed,
                            DissolveProfile profile, DissolveTextureController textureController) {
            this.targetUuid = targetUuid;
            this.entityId = entityId;
            this.elapsedTicks = Math.max(0, elapsedTicks);
            this.seed = seed;
            this.profile = profile == null ? DissolveProfile.DEFAULT : profile;
            this.textureController = textureController;
        }

        UUID targetUuid() {
            return targetUuid;
        }

        int entityId() {
            return entityId;
        }

        void setEntityId(int entityId) {
            if (this.entityId != entityId) {
                ENTITY_TO_UUID.remove(this.entityId);
                this.entityId = entityId;
                ENTITY_TO_UUID.put(entityId, targetUuid);
            }
        }

        int elapsedTicks() {
            return elapsedTicks;
        }

        void incrementElapsed() {
            elapsedTicks++;
        }

        long seed() {
            return seed;
        }

        DissolveProfile profile() {
            return profile;
        }

        DissolveTextureController textureController() {
            return textureController;
        }
    }
}
