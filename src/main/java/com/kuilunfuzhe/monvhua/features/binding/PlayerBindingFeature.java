package com.kuilunfuzhe.monvhua.features.binding;

import com.kuilunfuzhe.monvhua.features.carryentity.CarryManager;
import com.kuilunfuzhe.monvhua.network.binding.BindingPackets;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PlayerBindingFeature {
    public static final double DEFAULT_LENGTH = 6.0D;
    public static final double MIN_LENGTH = 2.0D;
    public static final double MAX_LENGTH = 16.0D;
    public static final double LENGTH_STEP = 0.5D;

    private static final int STRUGGLE_THRESHOLD = 3;
    private static final double SOFT_PULL_MARGIN = 0.15D;
    private static final double HARD_CLAMP_MARGIN = 3.0D;
    private static final double MAX_PULL_SPEED = 0.85D;
    private static final Map<UUID, BindingState> BINDINGS_BY_TARGET = new ConcurrentHashMap<>();

    private PlayerBindingFeature() {
    }

    public static void initialize() {
        UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClientSide || !(player instanceof ServerPlayer holder) || !(entity instanceof ServerPlayer target)) {
                return InteractionResult.PASS;
            }
            ItemStack stack = player.getItemInHand(hand);
            if (!stack.is(Items.LEAD) || holder == target) {
                return InteractionResult.PASS;
            }
            bind(holder, target, stack);
            return InteractionResult.SUCCESS_SERVER;
        });

        ServerTickEvents.END_SERVER_TICK.register(PlayerBindingFeature::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> syncAllTo(handler.getPlayer()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> cleanupForDisconnect(handler.getPlayer()));

        ServerPlayNetworking.registerGlobalReceiver(BindingPackets.AdjustLengthC2S.ID, (packet, context) ->
                context.server().execute(() -> adjustLength(context.player(), packet.direction())));
        ServerPlayNetworking.registerGlobalReceiver(BindingPackets.StruggleC2S.ID, (packet, context) ->
                context.server().execute(() -> struggle(context.player())));
    }

    public static boolean isBoundTarget(ServerPlayer player) {
        return BINDINGS_BY_TARGET.containsKey(player.getUUID());
    }

    private static void bind(ServerPlayer holder, ServerPlayer target, ItemStack leadStack) {
        if (CarryManager.CARRIED_BY.containsKey(target) || CarryManager.CARRIED_ENTITIES.containsKey(target)) {
            holder.displayClientMessage(Component.literal("§c目标正在抱人状态中，无法拴住"), true);
            return;
        }
        BindingState previous = BINDINGS_BY_TARGET.get(target.getUUID());
        BindingState state = new BindingState(holder.getUUID(), target.getUUID(), DEFAULT_LENGTH);
        BINDINGS_BY_TARGET.put(target.getUUID(), state);
        state.struggleCount = 0;
        if (previous == null && !holder.isCreative()) {
            leadStack.shrink(1);
        }
        syncToAll(holder.getServer(), holder, target, state, true);
        holder.displayClientMessage(Component.literal("§b已用拴绳拴住 " + target.getName().getString()), true);
        target.displayClientMessage(Component.literal("§e你被 " + holder.getName().getString() + " 拴住了。潜行并空手右键 3 次可挣脱。"), false);
    }

    private static void adjustLength(ServerPlayer holder, int direction) {
        if (direction == 0 || !holder.getMainHandItem().is(Items.LEAD)) {
            return;
        }
        int adjusted = 0;
        double lastLength = DEFAULT_LENGTH;
        for (BindingState state : BINDINGS_BY_TARGET.values()) {
            if (!state.holderUuid.equals(holder.getUUID())) {
                continue;
            }
            ServerPlayer target = holder.getServer().getPlayerList().getPlayer(state.targetUuid);
            if (target == null) {
                removeBinding(holder.getServer(), state.targetUuid);
                continue;
            }
            state.length = Math.clamp(state.length + Math.signum(direction) * LENGTH_STEP, MIN_LENGTH, MAX_LENGTH);
            state.struggleCount = 0;
            lastLength = state.length;
            adjusted++;
            syncToAll(holder.getServer(), holder, target, state, true);
        }
        if (adjusted > 0) {
            holder.displayClientMessage(Component.literal("§b拴绳长度: " + formatLength(lastLength) + " 格"), true);
        }
    }

    private static void struggle(ServerPlayer target) {
        BindingState state = BINDINGS_BY_TARGET.get(target.getUUID());
        if (state == null) {
            return;
        }
        if (!target.isShiftKeyDown() || !target.getMainHandItem().isEmpty() || !target.getOffhandItem().isEmpty()) {
            return;
        }
        ServerPlayer holder = target.getServer().getPlayerList().getPlayer(state.holderUuid);
        if (holder == null) {
            removeBinding(target.getServer(), target.getUUID());
            return;
        }
        state.struggleCount++;
        if (state.struggleCount >= STRUGGLE_THRESHOLD) {
            removeBinding(target.getServer(), target.getUUID());
            holder.displayClientMessage(Component.literal("§c" + target.getName().getString() + " 挣脱了拴绳"), false);
            target.displayClientMessage(Component.literal("§a你挣脱了拴绳"), false);
        } else {
            target.displayClientMessage(Component.literal("§e挣脱进度: " + state.struggleCount + "/" + STRUGGLE_THRESHOLD), true);
        }
    }

    private static void tick(MinecraftServer server) {
        Iterator<Map.Entry<UUID, BindingState>> iterator = BINDINGS_BY_TARGET.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, BindingState> entry = iterator.next();
            BindingState state = entry.getValue();
            ServerPlayer holder = server.getPlayerList().getPlayer(state.holderUuid);
            ServerPlayer target = server.getPlayerList().getPlayer(state.targetUuid);
            if (holder == null || target == null || !holder.isAlive() || !target.isAlive()
                    || holder.level() != target.level()
                    || !isHoldingLead(holder)
                    || CarryManager.CARRIED_BY.containsKey(target)
                    || CarryManager.CARRIED_ENTITIES.containsKey(target)) {
                iterator.remove();
                sendRemove(server, state);
                continue;
            }
            enforceDistance(holder, target, state.length);
        }
    }

    private static boolean isHoldingLead(ServerPlayer player) {
        return player.getMainHandItem().is(Items.LEAD) || player.getOffhandItem().is(Items.LEAD);
    }

    private static void enforceDistance(ServerPlayer holder, ServerPlayer target, double length) {
        Vec3 holderAnchor = holder.position().add(0.0D, holder.getEyeHeight() * 0.75D, 0.0D);
        Vec3 targetAnchor = target.position().add(0.0D, target.getEyeHeight() * 0.65D, 0.0D);
        Vec3 offset = targetAnchor.subtract(holderAnchor);
        double distance = offset.length();
        if (distance <= length + SOFT_PULL_MARGIN || distance < 1.0E-4D) {
            return;
        }

        Vec3 directionToHolder = offset.normalize().reverse();
        double excess = distance - length;
        Vec3 velocity = target.getDeltaMovement().add(directionToHolder.scale(Math.min(MAX_PULL_SPEED, excess * 0.22D)));
        target.setDeltaMovement(velocity.x, Math.max(velocity.y, -0.35D), velocity.z);
        target.hurtMarked = true;
        target.fallDistance = 0.0F;

        if (excess > HARD_CLAMP_MARGIN) {
            Vec3 clamped = holderAnchor.add(offset.normalize().scale(length))
                    .subtract(0.0D, target.getEyeHeight() * 0.65D, 0.0D);
            target.teleportTo(clamped.x, clamped.y, clamped.z);
        }
    }

    private static void cleanupForDisconnect(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        removeBinding(server, player.getUUID());
        for (BindingState state : BINDINGS_BY_TARGET.values()) {
            if (state.holderUuid.equals(player.getUUID())) {
                removeBinding(server, state.targetUuid);
            }
        }
    }

    private static void removeBinding(MinecraftServer server, UUID targetUuid) {
        BindingState removed = BINDINGS_BY_TARGET.remove(targetUuid);
        if (removed != null) {
            sendRemove(server, removed);
        }
    }

    private static void syncAllTo(ServerPlayer receiver) {
        MinecraftServer server = receiver.getServer();
        if (server == null) {
            return;
        }
        for (BindingState state : BINDINGS_BY_TARGET.values()) {
            ServerPlayer holder = server.getPlayerList().getPlayer(state.holderUuid);
            ServerPlayer target = server.getPlayerList().getPlayer(state.targetUuid);
            if (holder != null && target != null) {
                ServerPlayNetworking.send(receiver, new BindingPackets.StateS2C(
                        state.holderUuid,
                        state.targetUuid,
                        holder.getId(),
                        target.getId(),
                        state.length,
                        true));
            }
        }
    }

    private static void syncToAll(MinecraftServer server, ServerPlayer holder, ServerPlayer target, BindingState state, boolean active) {
        if (server == null) {
            return;
        }
        BindingPackets.StateS2C packet = new BindingPackets.StateS2C(
                state.holderUuid,
                state.targetUuid,
                holder.getId(),
                target.getId(),
                state.length,
                active);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, packet);
        }
    }

    private static void sendRemove(MinecraftServer server, BindingState state) {
        if (server == null) {
            return;
        }
        ServerPlayer holder = server.getPlayerList().getPlayer(state.holderUuid);
        ServerPlayer target = server.getPlayerList().getPlayer(state.targetUuid);
        int holderId = holder != null ? holder.getId() : -1;
        int targetId = target != null ? target.getId() : -1;
        BindingPackets.StateS2C packet = new BindingPackets.StateS2C(
                state.holderUuid,
                state.targetUuid,
                holderId,
                targetId,
                state.length,
                false);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, packet);
        }
    }

    private static String formatLength(double length) {
        return String.format(java.util.Locale.ROOT, "%.1f", length);
    }

    private static final class BindingState {
        private final UUID holderUuid;
        private final UUID targetUuid;
        private double length;
        private int struggleCount;

        private BindingState(UUID holderUuid, UUID targetUuid, double length) {
            this.holderUuid = holderUuid;
            this.targetUuid = targetUuid;
            this.length = length;
        }
    }
}
