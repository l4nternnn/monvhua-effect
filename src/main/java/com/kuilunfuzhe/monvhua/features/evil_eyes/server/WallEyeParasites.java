package com.kuilunfuzhe.monvhua.features.evil_eyes.server;

import com.kuilunfuzhe.monvhua.features.evil_eyes.Evil_Eyes;
import com.kuilunfuzhe.monvhua.features.evil_eyes.WallEyeBodyPart;
import com.kuilunfuzhe.monvhua.network.evil_eyes.WallEyePackets;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class WallEyeParasites {
    private static final int GAZE_TICKS = 20 * 20;
    private static final int GRACE_TICKS = 3 * 20;
    private static final int EYE_TICKS = 180 * 20;
    private static final int RESONANCE_TICKS = 60 * 20;
    public static final int RADIUS = 8;
    private static final WallEyeBodyPart[] PARTS = WallEyeBodyPart.values();
    private static final int FULL_MASK = (1 << PARTS.length) - 1;
    private static final ResourceLocation MODIFIER =
            ResourceLocation.fromNamespaceAndPath("monvhua", "wall_eye_parasite");
    private static final Map<GazeKey, Gaze> GAZES = new HashMap<>();
    private static final Map<UUID, Infection> HOSTS = new HashMap<>();
    private static final Map<UUID, Integer> IMMUNE_UNTIL = new HashMap<>();

    private WallEyeParasites() {}

    static void register() {
        EntityTrackingEvents.START_TRACKING.register((entity, viewer) -> {
            if (entity instanceof ServerPlayer host) {
                Infection infection = HOSTS.get(host.getUUID());
                if (infection != null && infection.host == host) send(viewer, infection, infection.mask);
            }
        });
        EntityTrackingEvents.STOP_TRACKING.register((entity, viewer) -> {
            if (entity instanceof ServerPlayer host) {
                Infection infection = HOSTS.get(host.getUUID());
                if (infection != null && infection.host == host) send(viewer, infection, 0);
            }
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer player = handler.getPlayer();
            UUID id = player.getUUID();
            GAZES.keySet().removeIf(key -> key.owner.equals(id) || key.host.equals(id));
            Infection infection = HOSTS.remove(id);
            if (infection != null) refresh(infection, 0);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            HOSTS.clear();
            GAZES.clear();
            IMMUNE_UNTIL.clear();
        });
    }

    static void observe(ServerPlayer owner, ServerPlayer host, int now, int interval) {
        UUID ownerId = owner.getUUID();
        UUID hostId = host.getUUID();
        Infection infection = HOSTS.get(hostId);
        if (IMMUNE_UNTIL.getOrDefault(hostId, 0) > now || (infection != null
                && (!infection.owner.equals(ownerId) || infection.resonanceUntil != 0))) return;

        Gaze gaze = GAZES.computeIfAbsent(new GazeKey(ownerId, hostId), key -> new Gaze());
        if (gaze.world != host.level() || gaze.host != host) {
            gaze.world = host.level();
            gaze.host = host;
            gaze.progress = 0;
        } else {
            int elapsed = now - gaze.lastSeen;
            if (elapsed >= interval && elapsed <= GRACE_TICKS) gaze.progress += elapsed;
            else if (elapsed > GRACE_TICKS) gaze.progress = Math.max(0, gaze.progress - (elapsed - GRACE_TICKS));
        }
        gaze.lastSeen = now;
        if (gaze.progress < GAZE_TICKS) return;
        gaze.progress -= GAZE_TICKS;

        if (infection == null) {
            infection = new Infection(ownerId, host);
            HOSTS.put(hostId, infection);
            GAZES.keySet().removeIf(key -> key.host.equals(hostId) && !key.owner.equals(ownerId));
        }
        int remaining = FULL_MASK & ~infection.mask;
        if (remaining == 0) return;
        int choice = host.getRandom().nextInt(Integer.bitCount(remaining));
        while (choice-- > 0) remaining &= remaining - 1;
        int slot = Integer.numberOfTrailingZeros(remaining);
        infection.expiry[slot] = now + EYE_TICKS;
        int mask = infection.mask | (1 << slot);
        if (mask == FULL_MASK) {
            infection.resonanceUntil = now + RESONANCE_TICKS;
            host.displayClientMessage(Component.translatable("message.monvhua.wall_eye.resonance"), true);
            owner.displayClientMessage(Component.translatable("message.monvhua.wall_eye.resonance_watch",
                    host.getGameProfile().getName(), host.getGameProfile().getName()), false);
        }
        refresh(infection, mask);
    }

    static void tick(MinecraftServer server, int now) {
        var players = server.getPlayerList();
        IMMUNE_UNTIL.values().removeIf(until -> until <= now);
        GAZES.entrySet().removeIf(entry -> {
            Gaze gaze = entry.getValue();
            return now - gaze.lastSeen >= GRACE_TICKS + gaze.progress
                    || players.getPlayer(entry.getKey().host) != gaze.host || !gaze.host.isAlive()
                    || gaze.host.level() != gaze.world;
        });
        for (var iterator = HOSTS.values().iterator(); iterator.hasNext();) {
            Infection infection = iterator.next();
            ServerPlayer host = infection.host;
            int mask = infection.mask;
            if (players.getPlayer(host.getUUID()) != host || !WallEyeManager.targetEligible(host)) {
                mask = 0;
            } else if (infection.resonanceUntil != 0) {
                if (now >= infection.resonanceUntil) {
                    IMMUNE_UNTIL.put(host.getUUID(), now + RESONANCE_TICKS);
                    GAZES.keySet().removeIf(key -> key.host.equals(host.getUUID()));
                    mask = 0;
                }
            } else {
                for (WallEyeBodyPart part : PARTS) {
                    if (infection.expiry[part.ordinal()] <= now) mask &= ~part.bit();
                }
            }
            if (mask != infection.mask || host.level() != infection.world) refresh(infection, mask);
            if (mask == 0) iterator.remove();
        }
    }

    public static float healingMultiplier(ServerPlayer player) {
        Infection infection = HOSTS.get(player.getUUID());
        if (infection == null || infection.host != player || (infection.mask & WallEyeBodyPart.TORSO.bit()) == 0) {
            return 1f;
        }
        return infection.resonanceUntil == 0 ? 0.75f : 0.625f;
    }

    static void appendJournalRows(ServerPlayer owner, int now,
                                  Map<UUID, com.kuilunfuzhe.monvhua.network.evil_eyes.WallEyeJournalPackets.Row> rows) {
        for (Infection infection : HOSTS.values()) {
            if (canWatch(owner, infection.host)) {
                UUID id = infection.host.getUUID();
                rows.put(id, new com.kuilunfuzhe.monvhua.network.evil_eyes.WallEyeJournalPackets.Row(
                        id, infection.host.blockPosition(), 3, (infection.resonanceUntil - now + 19) / 20, 0, null));
            }
        }
    }

    static boolean canWatch(ServerPlayer owner, ServerPlayer host) {
        Infection infection = HOSTS.get(host.getUUID());
        return infection != null && infection.host == host && infection.resonanceUntil != 0
                && infection.owner.equals(owner.getUUID()) && host.level() == owner.level()
                && WallEyeManager.targetEligible(host) && WallEyeManager.eligible(owner)
                && Evil_Eyes.getRawMonvhuaScore(owner) > 90;
    }

    static boolean nearResonantHost(ServerPlayer owner) {
        return HOSTS.values().stream().anyMatch(eye -> eye.resonanceUntil != 0
                && eye.owner.equals(owner.getUUID()) && eye.host.level() == owner.level()
                && eye.host.distanceToSqr(owner) <= 32 * 32);
    }

    static void detectFromHosts(ServerPlayer owner, Set<UUID> detected) {
        for (Infection infection : HOSTS.values()) {
            ServerPlayer host = infection.host;
            ServerLevel world = host.level();
            if (!infection.owner.equals(owner.getUUID()) || world != owner.level()) continue;
            if (infection.resonanceUntil != 0) detected.add(host.getUUID());
            var origin = host.getEyePosition();
            for (ServerPlayer target : world.getEntitiesOfClass(ServerPlayer.class, new AABB(origin, origin).inflate(RADIUS),
                    player -> player != host && player != owner && WallEyeManager.targetEligible(player))) {
                if (detected.contains(target.getUUID())) continue;
                var end = target.getEyePosition();
                if (origin.distanceToSqr(end) <= RADIUS * RADIUS && WallEyeManager.loadedBetween(world, origin, end)
                        && world.clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, host)).getType() == HitResult.Type.MISS) {
                    detected.add(target.getUUID());
                }
            }
        }
    }

    private static void refresh(Infection infection, int mask) {
        infection.mask = mask;
        ServerPlayer host = infection.host;
        infection.world = host.level();
        double scale = infection.resonanceUntil == 0 ? 1 : 1.5;
        apply(host, Attributes.ATTACK_SPEED, infection, WallEyeBodyPart.RIGHT_ARM, -0.20, scale);
        apply(host, Attributes.BLOCK_BREAK_SPEED, infection, WallEyeBodyPart.LEFT_ARM, -0.25, scale);
        apply(host, Attributes.MOVEMENT_SPEED, infection, WallEyeBodyPart.RIGHT_LEG, -0.10, scale);
        apply(host, Attributes.JUMP_STRENGTH, infection, WallEyeBodyPart.LEFT_LEG, -0.20, scale);
        send(host, infection, mask);
        for (ServerPlayer viewer : PlayerLookup.tracking(host)) {
            if (viewer != host) send(viewer, infection, mask);
        }
    }

    private static void apply(ServerPlayer host, Holder<Attribute> attribute, Infection infection,
                              WallEyeBodyPart part, double amount, double scale) {
        var instance = host.getAttribute(attribute);
        if (instance == null) return;
        instance.removeModifier(MODIFIER);
        if ((infection.mask & part.bit()) != 0) {
            instance.addTransientModifier(new AttributeModifier(MODIFIER, amount * scale,
                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void send(ServerPlayer viewer, Infection infection, int mask) {
        if (ServerPlayNetworking.canSend(viewer, WallEyePackets.Parasite.ID)) {
            ServerPlayNetworking.send(viewer, new WallEyePackets.Parasite(infection.world.dimension().location(),
                    infection.host.getUUID(), mask, infection.resonanceUntil != 0,
                    infection.owner.equals(viewer.getUUID())));
        }
    }

    private record GazeKey(UUID owner, UUID host) {}

    private static final class Gaze {
        ServerLevel world;
        ServerPlayer host;
        int progress;
        int lastSeen;
    }

    private static final class Infection {
        final UUID owner;
        final ServerPlayer host;
        final int[] expiry = new int[PARTS.length];
        ServerLevel world;
        int mask;
        int resonanceUntil;

        Infection(UUID owner, ServerPlayer host) {
            this.owner = owner;
            this.host = host;
            this.world = host.level();
        }
    }
}
