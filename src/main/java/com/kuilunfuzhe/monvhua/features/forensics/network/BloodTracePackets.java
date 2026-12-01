package com.kuilunfuzhe.monvhua.features.forensics.network;

import com.kuilunfuzhe.monvhua.features.forensics.ForensicConfig;
import com.kuilunfuzhe.monvhua.features.forensics.blood.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import java.util.*;

public final class BloodTracePackets {
    public static final int MAX_PATCHES = 16;
    // At most 16 compact patches (< 16 KiB) and 256 removal IDs (< 10 KiB) per packet.
    public record Sync(String dimension, long generation, boolean clear, List<BloodPatch> patches, List<String> removals) implements CustomPacketPayload {
        public Sync { patches=List.copyOf(patches);removals=List.copyOf(removals);if(patches.size()>MAX_PATCHES||removals.size()>256)throw new IllegalArgumentException("Blood packet exceeds budget"); }
        public static final Type<Sync> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "blood_sync_v3"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> CODEC = StreamCodec.ofMember(Sync::write, Sync::new);
        private Sync(RegistryFriendlyByteBuf b) { this(b.readUtf(128), b.readLong(), b.readBoolean(), readPatches(b), readRemovals(b)); }
        private static int count(RegistryFriendlyByteBuf b, int max) { int n = b.readVarInt(); if (n < 0 || n > max) throw new IllegalArgumentException("Invalid blood packet size"); return n; }
        private static List<BloodPatch> readPatches(RegistryFriendlyByteBuf b) {
            int n = count(b, MAX_PATCHES); List<BloodPatch> list = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                var p = new BloodPatch(b.readUtf(36), b.readBlockPos(), b.readEnum(Direction.class), b.readFloat(), b.readFloat(), b.readFloat(), b.readUnsignedByte(), b.readLong(), b.readVarInt(), b.readUtf(256));
                if (!Float.isFinite(p.u()) || !Float.isFinite(p.v()) || Math.abs(p.u()) > 2 || Math.abs(p.v()) > 2
                        || !Float.isFinite(p.radius()) || p.radius() <= 0 || p.radius() > .85f || p.kind() > 4 || p.revision() < 1) throw new IllegalArgumentException("Invalid blood geometry");
                list.add(p);
            }
            return List.copyOf(list);
        }
        private static List<String> readRemovals(RegistryFriendlyByteBuf b) { int n = count(b, 256); List<String> list = new ArrayList<>(n); for (int i = 0; i < n; i++) list.add(b.readUtf(36)); return List.copyOf(list); }
        private void write(RegistryFriendlyByteBuf b) {
            b.writeUtf(dimension, 128); b.writeLong(generation); b.writeBoolean(clear); b.writeVarInt(patches.size());
            for (var p : patches) { b.writeUtf(p.id(), 36); b.writeBlockPos(p.pos()); b.writeEnum(p.face()); b.writeFloat(p.u()); b.writeFloat(p.v()); b.writeFloat(p.radius()); b.writeByte(p.kind()); b.writeLong(p.seed()); b.writeVarInt(p.revision()); b.writeUtf(p.treatment(),256); }
            b.writeVarInt(removals.size()); for (String id : removals) b.writeUtf(id, 36);
        }
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }
    public record Inspect() implements CustomPacketPayload {
        public static final Type<Inspect> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "blood_inspect"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Inspect> CODEC = StreamCodec.ofMember((p, b) -> {}, b -> new Inspect());
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }
    private static final Map<UUID, Window> WINDOWS = new HashMap<>();
    private static final Map<UUID, Integer> REQUESTS = new HashMap<>();
    private static long sequence;
    private static final class Window {
        final String dimension; final long generation = ++sequence;
        boolean clear = true; final Map<String, BloodPatch> known = new HashMap<>();
        Window(String dimension) { this.dimension = dimension; }
    }
    public static void register() {
        PayloadTypeRegistry.playS2C().register(Sync.ID, Sync.CODEC);
        PayloadTypeRegistry.playC2S().register(Inspect.ID, Inspect.CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (BloodRules.enabled() && !ServerPlayNetworking.canSend(handler.player, Sync.ID))
                handler.disconnect(Component.literal("线索系统版本不一致，请更新到包含第五阶段的客户端模组"));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> { WINDOWS.remove(h.player.getUUID()); REQUESTS.remove(h.player.getUUID()); });
        net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> WINDOWS.remove(player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> { WINDOWS.clear(); REQUESTS.clear(); });
        ServerPlayNetworking.registerGlobalReceiver(Inspect.ID, (p, c) -> c.server().execute(() -> BloodTraceService.safe(() -> {
            int tick = c.server().getTickCount(); UUID id = c.player().getUUID();
            if (tick - REQUESTS.getOrDefault(id, tick - 10) < 5) return;
            REQUESTS.put(id, tick);
            for (String line : BloodInspection.inspect(c.player())) c.player().displayClientMessage(Component.literal(line), false);
        })));
    }
    public static void tick(MinecraftServer server) {
        if (server.getTickCount() % 5 != 0) return;
        Map<ServerLevel, Set<BlockPos>> validated = new IdentityHashMap<>();
        Map<ServerLevel,Map<BloodPatch,BloodPatch>> projections=new IdentityHashMap<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!ServerPlayNetworking.canSend(player, Sync.ID)) continue;
            sync(player, validated.computeIfAbsent((ServerLevel) player.level(), w -> new HashSet<>()),projections.computeIfAbsent((ServerLevel)player.level(),w->new HashMap<>()));
        }
    }
    private static void sync(ServerPlayer player, Set<BlockPos> validated,Map<BloodPatch,BloodPatch> projections) {
        ServerLevel world = (ServerLevel) player.level(); String dimension = world.dimension().location().toString();
        Window window = WINDOWS.get(player.getUUID());
        if (window == null || !window.dimension.equals(dimension)) { window = new Window(dimension); WINDOWS.put(player.getUUID(), window); }
        Map<String, BloodPatch> wanted = new LinkedHashMap<>();
        if (BloodRules.enabled()) {
            var store = BloodTraceStore.get(world); ChunkPos center = player.chunkPosition();
            int radius = Math.min(ForensicConfig.current.blood.syncRadius, player.getServer().getPlayerList().getViewDistance());
            for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
                if (!world.hasChunk(center.x + x, center.z + z)) continue;
                for (var e : store.chunk(ChunkPos.asLong(center.x + x, center.z + z))) {
                    if (e.patch().kind() >= 2 && !ForensicConfig.current.transfer.enabled) continue;
                    if (validated.add(e.patch().pos())) BloodTraceService.validate(world, e.patch().pos());
                    if (store.entry(e.patch().id()) != null) {var projected=projections.computeIfAbsent(e.patch(),p->BloodVisibility.project(world,p));if(projected.treatment().chars().anyMatch(alpha->alpha>0))wanted.put(e.patch().id(),projected);}
                }
            }
        }
        List<String> removals = new ArrayList<>();
        for (String id : window.known.keySet()) if (!wanted.containsKey(id) && removals.size() < 256) removals.add(id);
        List<BloodPatch> updates = new ArrayList<>();
        for (var p : wanted.values()) if (!p.equals(window.known.get(p.id())) && updates.size() < MAX_PATCHES) updates.add(p);
        if (window.clear || !updates.isEmpty() || !removals.isEmpty()) {
            ServerPlayNetworking.send(player, new Sync(dimension, window.generation, window.clear, List.copyOf(updates), List.copyOf(removals)));
            window.clear = false; removals.forEach(window.known::remove); for (var p : updates) window.known.put(p.id(), p);
        }
    }
}
