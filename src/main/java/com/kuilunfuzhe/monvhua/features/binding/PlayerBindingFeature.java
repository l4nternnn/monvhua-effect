package com.kuilunfuzhe.monvhua.features.binding;

import com.kuilunfuzhe.monvhua.features.carryentity.CarryManager;
import com.kuilunfuzhe.monvhua.features.forensics.physics.CorpseResidentManager;
import com.kuilunfuzhe.monvhua.network.binding.BindingPackets;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.LeadItem;
import net.minecraft.world.phys.Vec3;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class PlayerBindingFeature {
    public static final double DEFAULT_LENGTH = 6;
    public static final double MIN_LENGTH = 2;
    public static final double MAX_LENGTH = 16;
    public static final double LENGTH_STEP = .5;

    private static final int STRUGGLE_THRESHOLD = 3;
    private static final double SOFT_PULL_MARGIN = .15;
    private static final double HARD_CLAMP_MARGIN = 3;
    private static final Map<UUID, BindingState> bindings = new HashMap<>();

    private PlayerBindingFeature() {}

    public static void initialize() {
        UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (!(player instanceof ServerPlayer holder) || holder.isSpectator()) return InteractionResult.PASS;
            if (entity instanceof LeashFenceKnotEntity knot && !holder.getItemInHand(hand).is(Items.SHEARS)) {
                return transfer(holder, knot.getPos(), knot);
            }
            if (!(entity instanceof ServerPlayer target) || target == holder || target.isSpectator()
                    || !holder.getItemInHand(hand).is(Items.LEAD)) return InteractionResult.PASS;
            if (carrying(target)) {
                holder.displayClientMessage(Component.literal("目标正在抱人，无法拴住"), true);
            } else if (bind(holder, target, hand, false)) {
                target.displayClientMessage(Component.literal("你被 " + holder.getName().getString() + " 拴住了。潜行并空手右键 3 次可挣脱。"), false);
            }
            return InteractionResult.SUCCESS_SERVER;
        });
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!(player instanceof ServerPlayer holder) || holder.isSpectator()
                    || holder.getItemInHand(hand).is(Items.SHEARS)) return InteractionResult.PASS;
            return transfer(holder, hit.getBlockPos(), null);
        });
        ServerTickEvents.START_SERVER_TICK.register(PlayerBindingFeature::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> bindings.clear());
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            for (var state : bindings.values()) send(handler.getPlayer(), state.packet(true));
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID id = handler.getPlayer().getUUID();
            for (var state : List.copyOf(bindings.values())) {
                if (state.holder.equals(id) && state.knot == null || !state.corpse && state.target.equals(id)) {
                    remove(server, state);
                }
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(BindingPackets.AdjustLengthC2S.ID, (packet, context) ->
                adjustLength(context.player(), packet.direction()));
        ServerPlayNetworking.registerGlobalReceiver(BindingPackets.StruggleC2S.ID, (packet, context) ->
                struggle(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(BindingPackets.BindCorpseC2S.ID, (packet, context) -> {
            var player = context.player();
            InteractionHand hand = packet.offhand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            if (player.isSpectator() || !player.isAlive() || !player.getItemInHand(hand).is(Items.LEAD)) return;
            if (bindings.containsKey(packet.target())) return;
            var target = CorpseResidentManager.leashTarget(player, packet.target());
            if (target == null) {
                player.displayClientMessage(Component.literal("当前尸体无法牵引"), true);
                return;
            }
            bind(player, target, hand, true);
        });
    }

    public static boolean isBoundTarget(ServerPlayer player) {
        return bindings.containsKey(player.getUUID());
    }

    public static boolean isCorpseBound(UUID id) {
        var state = bindings.get(id);
        return state != null && state.corpse;
    }

    public static boolean usesKnot(LeashFenceKnotEntity knot) {
        return bindings.values().stream().anyMatch(state -> state.knot == knot);
    }

    public record CorpseRope(Vec3 anchor, double length, boolean fixed) {}

    public static CorpseRope corpseRope(UUID id) {
        var state = bindings.get(id);
        if (state == null || !state.corpse) return null;
        return new CorpseRope(anchor(state.endpoint()), state.length, state.knot != null);
    }

    private static boolean bind(ServerPlayer holder, Entity target, InteractionHand hand, boolean corpse) {
        var previous = bindings.get(target.getUUID());
        if (previous != null) {
            holder.displayClientMessage(Component.literal("目标已经被拴住"), true);
            return false;
        }
        ItemStack lead = holder.getItemInHand(hand);
        var state = new BindingState(holder, target, hand, corpse);
        if (!holder.isCreative()) lead.shrink(1);
        state.lastLead = lead.isEmpty();
        bindings.put(state.target, state);
        broadcast(holder.getServer(), state, true);
        holder.displayClientMessage(Component.literal(corpse ? "已拴住尸体" : "已用拴绳拴住 " + target.getName().getString()), true);
        return true;
    }

    private static InteractionResult transfer(ServerPlayer holder, BlockPos fence, LeashFenceKnotEntity knot) {
        ServerLevel world = holder.level();
        if (!world.getBlockState(fence).is(BlockTags.FENCES) || (knot != null && !knot.isAlive())) return InteractionResult.PASS;
        var states = bindings.values().stream().filter(state -> state.knot == null && state.holder.equals(holder.getUUID())
                && validHolder(holder, state) && state.world == world && state.entity.level() == world && !state.entity.isRemoved()).toList();
        if (states.isEmpty()) return InteractionResult.PASS;
        if (knot == null) knot = LeashFenceKnotEntity.getOrCreateKnot(world, fence);
        for (var state : states) {
            state.knot = knot;
            state.struggles = 0;
            broadcast(holder.getServer(), state, true);
        }
        LeadItem.bindPlayerMobs(holder, world, fence);
        return InteractionResult.SUCCESS_SERVER;
    }

    private static void adjustLength(ServerPlayer holder, int direction) {
        if (direction == 0 || !holder.getMainHandItem().is(Items.LEAD)) return;
        for (var state : bindings.values()) {
            if (state.knot != null || !state.holder.equals(holder.getUUID())) continue;
            state.length = Math.clamp(state.length + Math.signum(direction) * LENGTH_STEP, MIN_LENGTH, MAX_LENGTH);
            state.struggles = 0;
            broadcast(holder.getServer(), state, true);
            holder.displayClientMessage(Component.literal("拴绳长度 " + state.length + " 格"), true);
        }
    }

    private static void struggle(ServerPlayer target) {
        var state = bindings.get(target.getUUID());
        if (state == null || !target.isShiftKeyDown() || !target.getMainHandItem().isEmpty()
                || !target.getOffhandItem().isEmpty()) return;
        if (++state.struggles >= STRUGGLE_THRESHOLD) {
            remove(target.getServer(), state);
            target.displayClientMessage(Component.literal("你挣脱了拴绳"), false);
            if (state.knot == null) {
                var holder = target.getServer().getPlayerList().getPlayer(state.holder);
                if (holder != null) holder.displayClientMessage(Component.literal(target.getName().getString() + " 挣脱了拴绳"), false);
            }
        } else {
            target.displayClientMessage(Component.literal("挣脱进度 " + state.struggles + "/" + STRUGGLE_THRESHOLD), true);
        }
    }

    private static void tick(MinecraftServer server) {
        for (var state : List.copyOf(bindings.values())) {
            var entity = state.entity;
            boolean invalidTarget = entity.isRemoved() || entity.level() != state.world
                    || (state.corpse ? !CorpseResidentManager.leashAvailable(entity)
                            : !entity.isAlive() || carrying((ServerPlayer)entity));
            boolean invalidAnchor = state.knot == null ? !validHolder(state.player, state)
                    : state.knot.isRemoved() || !state.knot.survives();
            if (invalidTarget || invalidAnchor) {
                remove(server, state);
            } else if (!state.corpse) {
                enforceDistance(anchor(state.endpoint()), (ServerPlayer)entity, state.length);
            }
        }
    }

    private static boolean carrying(ServerPlayer player) {
        return CarryManager.CARRIED_BY.containsKey(player) || CarryManager.CARRIED_ENTITIES.containsKey(player);
    }

    private static boolean validHolder(ServerPlayer holder, BindingState state) {
        return holder.isAlive() && !holder.isRemoved() && !holder.isSpectator() && holder.level() == state.world
                && (holder.getMainHandItem().is(Items.LEAD) || holder.getOffhandItem().is(Items.LEAD)
                || state.lastLead && holder.getItemInHand(state.hand).isEmpty()
                        && (state.hand == InteractionHand.OFF_HAND || holder.getInventory().getSelectedSlot() == state.slot));
    }

    private static Vec3 anchor(Entity entity) {
        if (entity instanceof LeashFenceKnotEntity knot) return knot.getRopeHoldPosition(1);
        return entity.position().add(0, entity.getEyeHeight() * .75, 0);
    }

    private static void enforceDistance(Vec3 anchor, ServerPlayer target, double length) {
        double height = target.getEyeHeight() * .65;
        Vec3 offset = target.position().add(0, height, 0).subtract(anchor);
        double distance = offset.length();
        if (distance <= length + SOFT_PULL_MARGIN) return;
        Vec3 direction = offset.scale(1 / distance);
        double excess = distance - length;
        Vec3 velocity = target.getDeltaMovement().subtract(direction.scale(Math.min(.85, excess * .22)));
        target.setDeltaMovement(velocity.x, Math.max(velocity.y, -.35), velocity.z);
        target.hurtMarked = true;
        target.fallDistance = 0;
        if (excess > HARD_CLAMP_MARGIN) {
            Vec3 clamped = anchor.add(direction.scale(length)).subtract(0, height, 0);
            target.teleportTo(clamped.x, clamped.y, clamped.z);
        }
    }

    private static void remove(MinecraftServer server, BindingState state) {
        if (bindings.remove(state.target, state)) {
            broadcast(server, state, false);
            if (state.knot != null && !state.knot.isRemoved() && !usesKnot(state.knot)
                    && net.minecraft.world.entity.Leashable.leashableLeashedTo(state.knot).isEmpty()) state.knot.discard();
        }
    }

    private static void send(ServerPlayer player, BindingPackets.StateS2C packet) {
        if (ServerPlayNetworking.canSend(player, BindingPackets.StateS2C.ID)) ServerPlayNetworking.send(player, packet);
    }

    private static void broadcast(MinecraftServer server, BindingState state, boolean active) {
        var packet = state.packet(active);
        for (var player : server.getPlayerList().getPlayers()) send(player, packet);
    }

    private static final class BindingState {
        final UUID holder;
        final UUID target;
        final ServerPlayer player;
        final Entity entity;
        final ServerLevel world;
        final InteractionHand hand;
        final int slot;
        final boolean corpse;
        double length = DEFAULT_LENGTH;
        int struggles;
        LeashFenceKnotEntity knot;
        boolean lastLead;

        BindingState(ServerPlayer player, Entity entity, InteractionHand hand, boolean corpse) {
            this.holder = player.getUUID();
            this.target = entity.getUUID();
            this.player = player;
            this.entity = entity;
            this.world = player.level();
            this.hand = hand;
            this.slot = player.getInventory().getSelectedSlot();
            this.corpse = corpse;
        }

        Entity endpoint() {
            return knot == null ? player : knot;
        }

        BindingPackets.StateS2C packet(boolean active) {
            Entity endpoint = endpoint();
            return new BindingPackets.StateS2C(endpoint.getUUID(), target, endpoint.getId(), entity.getId(),
                    length, active, knot != null, corpse, world.dimension().location());
        }
    }
}
