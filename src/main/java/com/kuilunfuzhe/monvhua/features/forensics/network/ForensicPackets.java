package com.kuilunfuzhe.monvhua.features.forensics.network;

import com.kuilunfuzhe.monvhua.features.forensics.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import java.util.*;

public final class ForensicPackets {
    public record CarryRequest(int target, boolean release,String mode,String part) implements CustomPacketPayload {
        public CarryRequest(int target,boolean release){this(target,release,"legacy","torso");}
        public static final Type<CarryRequest> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "forensic_carry"));
        public static final StreamCodec<RegistryFriendlyByteBuf, CarryRequest> CODEC = StreamCodec.ofMember(CarryRequest::write, CarryRequest::new);
        private CarryRequest(RegistryFriendlyByteBuf buf) { this(buf.readVarInt(), buf.readBoolean(),buf.readUtf(16),buf.readUtf(32)); }
        private void write(RegistryFriendlyByteBuf buf) { buf.writeVarInt(target); buf.writeBoolean(release);buf.writeUtf(mode,16);buf.writeUtf(part,32); }
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }
    public record Request(int target, String part, boolean cycle, int requestId,double eyeX,double eyeY,double eyeZ) implements CustomPacketPayload {
        public Request(int target,String part,boolean cycle,int requestId){this(target,part,cycle,requestId,Double.NaN,Double.NaN,Double.NaN);}
        public static final Type<Request> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "forensic_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.ofMember(Request::write, Request::new);
        private Request(RegistryFriendlyByteBuf buf) { this(buf.readVarInt(), buf.readUtf(32), buf.readBoolean(), buf.readVarInt(),buf.readDouble(),buf.readDouble(),buf.readDouble()); }
        private void write(RegistryFriendlyByteBuf buf) { buf.writeVarInt(target); buf.writeUtf(part, 32); buf.writeBoolean(cycle); buf.writeVarInt(requestId);buf.writeDouble(eyeX);buf.writeDouble(eyeY);buf.writeDouble(eyeZ); }
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }
    public record Result(int target, String part, int requestId, List<String> lines) implements CustomPacketPayload {
        public static final Type<Result> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "forensic_result"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Result> CODEC = StreamCodec.ofMember(Result::write, Result::new);
        private Result(RegistryFriendlyByteBuf buf) { this(buf.readVarInt(), buf.readUtf(32), buf.readVarInt(), readLines(buf)); }
        private static List<String> readLines(RegistryFriendlyByteBuf buf) {
            int size = buf.readVarInt(); if (size < 0 || size > 512) throw new IllegalArgumentException("Invalid inspection size");
            List<String> lines = new ArrayList<>(); for (int i = 0; i < size; i++) lines.add(buf.readUtf(512)); return List.copyOf(lines);
        }
        private void write(RegistryFriendlyByteBuf buf) { buf.writeVarInt(target); buf.writeUtf(part, 32); buf.writeVarInt(requestId); buf.writeVarInt(lines.size()); for (String line : lines) buf.writeUtf(line, 512); }
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }
    public record SummaryRequest(String corpse, String part, int requestId) implements CustomPacketPayload {
        public static final Type<SummaryRequest> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "forensic_summary_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SummaryRequest> CODEC = StreamCodec.ofMember(SummaryRequest::write, SummaryRequest::new);
        private SummaryRequest(RegistryFriendlyByteBuf buf) { this(buf.readUtf(64), buf.readUtf(32), buf.readVarInt()); }
        private void write(RegistryFriendlyByteBuf buf) { buf.writeUtf(corpse, 64); buf.writeUtf(part, 32); buf.writeVarInt(requestId); }
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }
    public record SummaryResult(String corpse, String part, int requestId, net.minecraft.nbt.CompoundTag snapshot) implements CustomPacketPayload {
        public static final Type<SummaryResult> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "forensic_summary_result"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SummaryResult> CODEC = StreamCodec.ofMember(SummaryResult::write, SummaryResult::new);
        private SummaryResult(RegistryFriendlyByteBuf buf) { this(buf.readUtf(64), buf.readUtf(32), buf.readVarInt(), Objects.requireNonNull(buf.readNbt())); }
        private void write(RegistryFriendlyByteBuf buf) { buf.writeUtf(corpse,64); buf.writeUtf(part,32); buf.writeVarInt(requestId); buf.writeNbt(snapshot); }
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }
    private static final Map<UUID, Integer> LAST_REQUEST = new HashMap<>();
    public static void register() {
        PayloadTypeRegistry.playC2S().register(CarryRequest.ID, CarryRequest.CODEC);
        PayloadTypeRegistry.playC2S().register(Request.ID, Request.CODEC);
        PayloadTypeRegistry.playS2C().register(Result.ID, Result.CODEC);
        PayloadTypeRegistry.playC2S().register(SummaryRequest.ID, SummaryRequest.CODEC);
        PayloadTypeRegistry.playS2C().register(SummaryResult.ID, SummaryResult.CODEC);
        ForensicSharePackets.register();
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {LAST_REQUEST.remove(handler.player.getUUID());CorpseInspectionContext.clear(handler.player.getUUID());});
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {LAST_REQUEST.clear();CorpseInspectionContext.clear();});
        ServerPlayNetworking.registerGlobalReceiver(Request.ID, (packet, context) -> context.server().execute(() -> {
            var player = context.player(); int now = context.server().getTickCount();
            Integer last = LAST_REQUEST.get(player.getUUID());
            if (last != null && now - last < 3) {
                if (!packet.cycle) ServerPlayNetworking.send(player, new Result(packet.target, packet.part, packet.requestId, List.of("检查过于频繁，请稍后重新选择部位")));
                return;
            }
            LAST_REQUEST.put(player.getUUID(), now);
            if (packet.cycle) {
                if (ForensicConfig.current.enabled && player.isAlive() && !player.isSpectator()) player.displayClientMessage(Component.literal(WeaponProfiles.cycle(player.getMainHandItem())), true);
            } else {
                java.util.List<String> lines;
                if (packet.part.equals("__stains")) {
                    Entity target = packet.target == -1 ? player : player.level().getEntity(packet.target);
                    lines = target instanceof net.minecraft.server.level.ServerPlayer other
                            ? com.kuilunfuzhe.monvhua.features.forensics.blood.BloodTransferService.inspect(player, other) : List.of();
                } else {
                    var camera=new net.minecraft.world.phys.Vec3(packet.eyeX,packet.eyeY,packet.eyeZ);
                    // Crouching interpolates the rendered eye. Accept only the small camera-height
                    // difference, keeping range, direction, obstruction and evidence authority server-side.
                    var eye=player.getEyePosition();
                    if(!Double.isFinite(camera.lengthSqr())||Math.abs(camera.x-eye.x)>.35||Math.abs(camera.z-eye.z)>.35||Math.abs(camera.y-eye.y)>.65)camera=eye;
                    lines = Forensics.inspect(player, packet.target, packet.part,camera);
                }
                ServerPlayNetworking.send(player, new Result(packet.target, packet.part, packet.requestId, lines));
            }
        }));
        ServerPlayNetworking.registerGlobalReceiver(SummaryRequest.ID, (packet, context) -> context.server().execute(() -> {
            var player = context.player();
            if (!ForensicConfig.current.enabled || !player.isAlive() || player.isSpectator()) return;
            String part = Forensics.PARTS.contains(packet.part()) ? packet.part() : "torso";
            int now = context.server().getTickCount();
            Integer last = LAST_REQUEST.put(player.getUUID(), now);
            if (last != null && now - last < 2) {
                var busy = new net.minecraft.nbt.CompoundTag(); busy.putString("message", "请求过于频繁，请重新选择");
                ServerPlayNetworking.send(player, new SummaryResult(packet.corpse(), part, packet.requestId(), busy)); return;
            }
            ServerPlayNetworking.send(player, new SummaryResult(packet.corpse(), part, packet.requestId(),
                    EvidenceSnapshots.summary(player, packet.corpse())));
        }));
        ServerPlayNetworking.registerGlobalReceiver(CarryRequest.ID, (packet, context) -> context.server().execute(() -> {
            var player = context.player();
            if (!ForensicConfig.current.enabled || !player.isAlive() || player.isSpectator()) return;
            if(packet.release()&&com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseGrabController.status(player.getUUID())!=null){
                com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseGrabController.release(player.getUUID());return;
            }
            var message = !packet.release()&&!packet.mode().equals("legacy")
                ? com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseTransportController.start(player,packet.target(),packet.mode(),packet.part())
                : com.kuilunfuzhe.monvhua.features.forensics.CorpseCarryService.handle(player, packet.target(), packet.release());
            if (message != null) player.displayClientMessage(Component.literal(message), true);
        }));
    }
}
