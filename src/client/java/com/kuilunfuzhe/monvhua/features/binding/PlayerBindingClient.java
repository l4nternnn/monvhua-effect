package com.kuilunfuzhe.monvhua.features.binding;

import com.kuilunfuzhe.monvhua.network.SafeClientNetworking;
import com.kuilunfuzhe.monvhua.features.forensics.CorpsePoseRecord;
import com.kuilunfuzhe.monvhua.features.physics_preview.PhysicsPoseDocument;
import com.kuilunfuzhe.monvhua.features.physics_preview.RemoteCorpsePhysics;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import com.kuilunfuzhe.monvhua.features.carryentity.CarryPoseClientState;
import com.kuilunfuzhe.monvhua.network.binding.BindingPackets;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerBindingClient {
    private static final Map<UUID, BindingView> BINDINGS_BY_TARGET = new ConcurrentHashMap<>();

    private PlayerBindingClient() {
    }

    public static void initialize() {
        ClientPlayNetworking.registerGlobalReceiver(BindingPackets.StateS2C.ID, (packet, context) ->
                context.client().execute(() -> receiveState(packet)));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> BINDINGS_BY_TARGET.clear());

        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (player instanceof LocalPlayer clientPlayer && isHoldingBinding(clientPlayer)
                    && !player.getItemInHand(hand).is(Items.SHEARS) && world.getBlockState(hitResult.getBlockPos()).is(BlockTags.FENCES)) {
                return InteractionResult.SUCCESS;
            }
            if (trySendStruggle(player, hand)) {
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });

        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (trySendStruggle(player, hand)) {
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }

    public static boolean handleScroll(double yOffset) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.screen != null || !client.player.getMainHandItem().is(Items.LEAD) || !isHoldingBinding(client.player)) {
            return false;
        }
        int direction = yOffset > 0.0D ? 1 : -1;
        SafeClientNetworking.send(new BindingPackets.AdjustLengthC2S(direction));
        return true;
    }

    public static boolean isBoundTarget(LocalPlayer player) {
        return player != null && BINDINGS_BY_TARGET.containsKey(player.getUUID());
    }

    public static boolean isHoldingBinding(LocalPlayer player) {
        if (player == null) {
            return false;
        }
        UUID playerUuid = player.getUUID();
        for (BindingView view : BINDINGS_BY_TARGET.values()) {
            if (!view.fence && view.holderUuid.equals(playerUuid)) {
                return true;
            }
        }
        return false;
    }

    public static void render(WorldRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || BINDINGS_BY_TARGET.isEmpty() || context.consumers() == null || context.matrixStack() == null) {
            return;
        }
        Vec3 camera = context.camera().getPosition();
        Matrix4f matrix = context.matrixStack().last().pose();
        VertexConsumer vertices = context.consumers().getBuffer(RenderType.leash());
        var liveCorpses = RemoteCorpsePhysics.views().stream()
                .map(view -> view.display()).collect(java.util.stream.Collectors.toSet());
        for (BindingView view : BINDINGS_BY_TARGET.values()) {
            if (!view.dimension.equals(client.level.dimension().location())) continue;
            if (view.corpse && liveCorpses.contains(view.targetUuid)) continue;
            Entity holder = entityByView(client, view.holderUuid, view.holderId);
            Entity target = entityByView(client, view.targetUuid, view.targetId);
            if (holder == null || target == null || holder.level() != target.level()) {
                continue;
            }
            float tick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            Vec3 end;
            if (view.corpse && target instanceof ItemDisplay display) {
                var record = CorpsePoseRecord.read(CorpsePoseRecord.data(display.getItemStack()));
                if (record.isEmpty()) continue;
                var pose = record.get();
                String root = pose.parts().containsKey("torso") ? "torso" : pose.parts().keySet().iterator().next();
                end = corpseAnchor(display.position(), pose.parts().get(root), pose.scale());
            } else {
                end = target.getPosition(tick).add(0, target.getEyeHeight() * .65, 0);
            }
            drawBinding(vertices, matrix, camera, target.level(), holderAnchor(holder, tick), end, view.length);
        }
    }

    private static void receiveState(BindingPackets.StateS2C packet) {
        if (!packet.active()) {
            BINDINGS_BY_TARGET.remove(packet.targetUuid());
            return;
        }
        BINDINGS_BY_TARGET.put(packet.targetUuid(),
                new BindingView(packet.holderUuid(), packet.targetUuid(), packet.holderId(), packet.targetId(), packet.length(),
                        packet.fence(), packet.corpse(), packet.dimension()));
    }

    private static boolean trySendStruggle(net.minecraft.world.entity.player.Player player, InteractionHand hand) {
        if (!(player instanceof LocalPlayer clientPlayer) || hand != InteractionHand.MAIN_HAND) {
            return false;
        }
        if (!isBoundTarget(clientPlayer) || !clientPlayer.isShiftKeyDown()) {
            return false;
        }
        if (CarryPoseClientState.isAnyCarrier(clientPlayer.getId()) || CarryPoseClientState.isCarried(clientPlayer.getId())) {
            return false;
        }
        if (!clientPlayer.getMainHandItem().isEmpty() || !clientPlayer.getOffhandItem().isEmpty()) {
            return false;
        }
        SafeClientNetworking.send(new BindingPackets.StruggleC2S());
        return true;
    }

    private static Entity entityByView(Minecraft client, UUID uuid, int entityId) {
        Entity byId = entityId >= 0 ? client.level.getEntity(entityId) : null;
        if (byId != null && byId.getUUID().equals(uuid)) {
            return byId;
        }
        for (Entity entity : client.level.entitiesForRendering()) {
            if (entity.getUUID().equals(uuid)) {
                return entity;
            }
        }
        return null;
    }

    public static boolean tryBindCorpse() {
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player == null || player.isSpectator() || isHoldingBinding(player)
                && client.hitResult instanceof net.minecraft.world.phys.BlockHitResult block
                && player.level().getBlockState(block.getBlockPos()).is(BlockTags.FENCES)
                || !ClientPlayNetworking.canSend(BindingPackets.BindCorpseC2S.ID)) return false;
        InteractionHand hand = player.getMainHandItem().is(Items.LEAD) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        if (!player.getItemInHand(hand).is(Items.LEAD)) return false;
        var hit = RemoteCorpsePhysics.pick(player);
        if (hit == null || BINDINGS_BY_TARGET.containsKey(hit.id())) return false;
        if (client.hitResult instanceof net.minecraft.world.phys.EntityHitResult target
                && !(target.getEntity() instanceof net.minecraft.world.entity.Interaction)
                && target.getLocation().distanceTo(player.getEyePosition()) <= hit.distance()) return false;
        SafeClientNetworking.send(new BindingPackets.BindCorpseC2S(hit.id(), hand == InteractionHand.OFF_HAND));
        return true;
    }

    public static void renderLiveCorpse(WorldRenderContext context, UUID id, Vec3 origin, PhysicsPoseDocument pose) {
        var view = BINDINGS_BY_TARGET.get(id);
        var client = Minecraft.getInstance();
        if (view == null || !view.corpse || client.level == null
                || !view.dimension.equals(client.level.dimension().location())) return;
        Entity holder = entityByView(client, view.holderUuid, view.holderId);
        if (holder == null) return;
        float tick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        drawBinding(context.consumers().getBuffer(RenderType.leash()),
                context.matrixStack().last().pose(), context.camera().getPosition(), client.level,
                holderAnchor(holder, tick), corpseAnchor(origin, pose.poses().get(pose.rootPart()), pose.scale()), view.length);
    }

    private static Vec3 corpseAnchor(Vec3 origin, PhysicsPoseDocument.Pose root, float scale) {
        var offset = root.rotation().transform(new org.joml.Vector3f(0, .1f * scale, 0));
        return origin.add(root.x() + offset.x, root.y() + offset.y, root.z() + offset.z);
    }

    private static Vec3 holderAnchor(Entity holder, float tick) {
        if (holder instanceof LeashFenceKnotEntity knot) return knot.getRopeHoldPosition(tick);
        return holder.getPosition(tick).add(0, holder.getEyeHeight() * .75, 0);
    }

    private static void drawBinding(VertexConsumer vertices, Matrix4f matrix, Vec3 camera,
                                    Level world, Vec3 start, Vec3 end, double length) {
        Vec3 delta = end.subtract(start);
        if (delta.lengthSqr() < 1.0E-6D) {
            return;
        }

        float dx = (float) delta.x;
        float dy = (float) delta.y;
        float dz = (float) delta.z;
        float horizontalInvLength = (float) (1.0D / Math.sqrt(dx * dx + dz * dz));
        if (!Float.isFinite(horizontalInvLength)) {
            horizontalInvLength = 0.0F;
        }
        float sideX = dz * horizontalInvLength * 0.025F;
        float sideZ = dx * horizontalInvLength * 0.025F;
        Vec3 origin = start.subtract(camera);
        int startBlockLight = lightLevel(world, LightLayer.BLOCK, start);
        int endBlockLight = lightLevel(world, LightLayer.BLOCK, end);
        int startSkyLight = lightLevel(world, LightLayer.SKY, start);
        int endSkyLight = lightLevel(world, LightLayer.SKY, end);
        float sag = (float)Math.min(1.25, Math.max(0, length - delta.length()) * .25);
        int segments = 24;
        for (int i = 0; i <= segments; i++) {
            emitVanillaLeashSegment(vertices, matrix, origin, dx, dy, dz, 0.05F, 0.05F, sideX, sideZ, i, false, sag,
                    startBlockLight, endBlockLight, startSkyLight, endSkyLight);
        }
        for (int i = segments; i >= 0; i--) {
            emitVanillaLeashSegment(vertices, matrix, origin, dx, dy, dz, 0.05F, 0.0F, sideX, sideZ, i, true, sag,
                    startBlockLight, endBlockLight, startSkyLight, endSkyLight);
        }
    }

    private static void emitVanillaLeashSegment(VertexConsumer vertices, Matrix4f matrix, Vec3 origin,
                                                float dx, float dy, float dz, float height, float yOffset,
                                                float sideX, float sideZ, int index, boolean reverse, float sag,
                                                int startBlockLight, int endBlockLight,
                                                int startSkyLight, int endSkyLight) {
        float t = index / 24.0F;
        int blockLight = Math.round(startBlockLight + (endBlockLight - startBlockLight) * t);
        int skyLight = Math.round(startSkyLight + (endSkyLight - startSkyLight) * t);
        int light = LightTexture.pack(blockLight, skyLight);
        float shade = (index % 2 == (reverse ? 1 : 0)) ? 0.7F : 1.0F;
        float red = 0.5F * shade;
        float green = 0.4F * shade;
        float blue = 0.3F * shade;
        float x = (float) origin.x + dx * t;
        float y = (float) origin.y + dy * t - 4 * sag * t * (1 - t);
        float z = (float) origin.z + dz * t;
        emitVertex(vertices, matrix, x - sideX, y + yOffset, z + sideZ, red, green, blue, light);
        emitVertex(vertices, matrix, x + sideX, y + height - yOffset, z - sideZ, red, green, blue, light);
    }

    private static void emitVertex(VertexConsumer vertices, Matrix4f matrix, float x, float y, float z,
                                   float red, float green, float blue, int light) {
        vertices.addVertex(matrix, x, y, z)
                .setColor(red, green, blue, 1.0F)
                .setLight(light);
    }

    private static int lightLevel(Level world, LightLayer type, Vec3 pos) {
        if (world == null) {
            return type == LightLayer.BLOCK ? 15 : 0;
        }
        return world.getBrightness(type, BlockPos.containing(pos));
    }

    private record BindingView(UUID holderUuid, UUID targetUuid, int holderId, int targetId, double length,
                               boolean fence, boolean corpse, ResourceLocation dimension) {
    }
}
