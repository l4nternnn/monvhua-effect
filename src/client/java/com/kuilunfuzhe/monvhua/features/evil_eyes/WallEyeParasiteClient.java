package com.kuilunfuzhe.monvhua.features.evil_eyes;

import com.kuilunfuzhe.monvhua.network.evil_eyes.WallEyePackets;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.stream.Collectors;

public final class WallEyeParasiteClient {
    private static final Map<UUID, WallEyePackets.Parasite> HOSTS = new HashMap<>();
    private static final Map<PlayerRenderState, UUID> MODELS = new WeakHashMap<>();
    private static final Vec3 FRONT = new Vec3(0, 0, -1);
    private static ClientLevel level;
    private static Set<Vec3> lights = Set.of();

    private WallEyeParasiteClient() {}

    public static void capture(PlayerRenderState state, UUID player) {
        MODELS.put(state, player);
    }

    static Set<Vec3> lights() {
        return lights;
    }

    static void initialize() {
        ClientPlayNetworking.registerGlobalReceiver(WallEyePackets.Parasite.ID, (packet, context) -> {
            syncWorld(context.client().level);
            if (level == null || !packet.dimension().equals(level.dimension().location())) return;
            if (packet.mask() == 0) HOSTS.remove(packet.host());
            else HOSTS.put(packet.host(), packet);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> syncWorld(null));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            syncWorld(client.level);
            if (level == null || !WallEyeClient.inMode() || HOSTS.isEmpty()) {
                lights = Set.of();
            } else if (level.getGameTime() % 10 == 0) {
                // Quantize positions so movement does not cancel a tile capture every tick.
                lights = level.players().stream().filter(player -> {
                    var infection = HOSTS.get(player.getUUID());
                    return infection != null && infection.owned() && infection.resonant();
                }).map(player -> {
                    var pos = player.getEyePosition();
                    return new Vec3(cellCenter(pos.x), cellCenter(pos.y), cellCenter(pos.z));
                }).collect(Collectors.toUnmodifiableSet());
            }
        });
        LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            if (renderer instanceof PlayerRenderer player) helper.register(new Layer(player));
        });
        HudRenderCallback.EVENT.register((gui, delta) -> {
            var client = Minecraft.getInstance();
            if (client.player == null || client.level != level || client.screen != null || client.options.hideGui
                    || client.getCameraEntity() != client.player) return;
            var infection = HOSTS.get(client.player.getUUID());
            if (infection == null || (infection.mask() & WallEyeBodyPart.HEAD.bit()) == 0) return;
            long clock = level.getGameTime();
            int phase = Math.floorMod(clock, 90);
            int duration = infection.resonant() ? 24 : 16;
            if (phase >= duration) return;
            int frame = WallEyeClient.animationFrame(client.player.getUUID(), clock);
            int alpha = Math.min(phase + 1, duration - phase) * (infection.resonant() ? 18 : 14);
            int x = Math.floorMod(clock / 90, 2) == 0 ? 12 : gui.guiWidth() - 36;
            int y = gui.guiHeight() * 2 / 5;
            gui.blit(RenderPipelines.GUI_TEXTURED, WallEyeClient.TEXTURE, x, y, frame * 24, 0,
                    24, 16, 192, 16, (alpha << 24) | 0xFFFFFF);
        });
    }

    private static double cellCenter(double value) {
        return Math.floor(value / 2) * 2 + 1;
    }

    private static void syncWorld(ClientLevel current) {
        if (level == current) return;
        level = current;
        HOSTS.clear();
        lights = Set.of();
    }

    private static final class Layer extends RenderLayer<PlayerRenderState, PlayerModel> {
        Layer(PlayerRenderer renderer) { super(renderer); }

        @Override
        public void render(PoseStack matrices, MultiBufferSource consumers, int light,
                           PlayerRenderState state, float yaw, float pitch) {
            var infection = HOSTS.get(MODELS.get(state));
            if (infection == null || state.isInvisible || level == null) return;
            var model = getParentModel();
            var vertices = consumers.getBuffer(RenderType.entityCutoutNoCull(WallEyeClient.TEXTURE));
            long time = level.getGameTime();
            int frame = infection.resonant() ? (int) (time / 5 % 4)
                    : WallEyeClient.animationFrame(infection.host(), time);
            int mask = infection.mask();
            draw(mask, WallEyeBodyPart.HEAD, model.head, matrices, vertices, frame, 0, -4, -4.75, 2.5);
            draw(mask, WallEyeBodyPart.TORSO, model.body, matrices, vertices, frame, 0, 5, -3.15, 3);
            draw(mask, WallEyeBodyPart.RIGHT_ARM, model.rightArm, matrices, vertices, frame, -1, 4, -3, 1.35);
            draw(mask, WallEyeBodyPart.LEFT_ARM, model.leftArm, matrices, vertices, frame, 1, 4, -3, 1.35);
            draw(mask, WallEyeBodyPart.RIGHT_LEG, model.rightLeg, matrices, vertices, frame, 0, 6, -3, 1.6);
            draw(mask, WallEyeBodyPart.LEFT_LEG, model.leftLeg, matrices, vertices, frame, 0, 6, -3, 1.6);
        }

        private static void draw(int mask, WallEyeBodyPart slot, ModelPart part, PoseStack pose,
                                 com.mojang.blaze3d.vertex.VertexConsumer vertices, int frame,
                                 double x, double y, double z, double halfWidth) {
            if ((mask & slot.bit()) == 0 || !part.visible) return;
            pose.pushPose();
            part.translateAndRotate(pose);
            var matrix = pose.last().pose();
            double hw = halfWidth / 16;
            double hh = hw * 2 / 3;
            Vec3 center = new Vec3(x / 16, y / 16, z / 16);
            float u = frame / 8f;
            float end = (frame + 1) / 8f;
            WallEyeClient.vertex(vertices, matrix, center.add(-hw, -hh, 0), FRONT, u, 0);
            WallEyeClient.vertex(vertices, matrix, center.add(-hw, hh, 0), FRONT, u, 1);
            WallEyeClient.vertex(vertices, matrix, center.add(hw, hh, 0), FRONT, end, 1);
            WallEyeClient.vertex(vertices, matrix, center.add(hw, -hh, 0), FRONT, end, 0);
            pose.popPose();
        }
    }
}
