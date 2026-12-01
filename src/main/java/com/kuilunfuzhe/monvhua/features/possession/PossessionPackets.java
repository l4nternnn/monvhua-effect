package com.kuilunfuzhe.monvhua.features.possession;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class PossessionPackets {
    private PossessionPackets() {
    }

    public static void registerC2S() {
        StopC2S.register();
        InputC2S.register();
        SelectSlotC2S.register();
        ActionC2S.register();
    }

    public static void registerS2C() {
        StateS2C.register();
        VisualStateS2C.register();
        SwingS2C.register();
        HotbarS2C.register();
        InventoryS2C.register();
    }

    public record StopC2S() implements CustomPacketPayload {
        public static final Type<StopC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "possession_stop"));
        public static final StreamCodec<FriendlyByteBuf, StopC2S> CODEC = StreamCodec.unit(new StopC2S());
        private static boolean registered = false;

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    public record InputC2S(int sequence, Input input, float yaw, float pitch) implements CustomPacketPayload {
        public static final Type<InputC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "possession_input"));
        public static final StreamCodec<FriendlyByteBuf, InputC2S> CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, InputC2S::sequence,
                Input.STREAM_CODEC, InputC2S::input,
                ByteBufCodecs.FLOAT, InputC2S::yaw,
                ByteBufCodecs.FLOAT, InputC2S::pitch,
                InputC2S::new
        );
        private static boolean registered = false;

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    public record SelectSlotC2S(int slot) implements CustomPacketPayload {
        public static final Type<SelectSlotC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "possession_select_slot"));
        public static final StreamCodec<FriendlyByteBuf, SelectSlotC2S> CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, SelectSlotC2S::slot,
                SelectSlotC2S::new
        );
        private static boolean registered = false;

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    public record ActionC2S(int action) implements CustomPacketPayload {
        public static final int ATTACK = 0;
        public static final int USE = 1;
        public static final int RELEASE_USE = 2;
        public static final int BREAKING = 3;
        public static final int BREAK_ABORT = 4;
        public static final int SWAP_OFFHAND = 5;
        public static final int DROP_ITEM = 6;
        public static final int DROP_STACK = 7;

        public static final Type<ActionC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "possession_action"));
        public static final StreamCodec<FriendlyByteBuf, ActionC2S> CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, ActionC2S::action,
                ActionC2S::new
        );
        private static boolean registered = false;

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    public record StateS2C(boolean active, int targetEntityId, UUID targetUuid, int lockedWandSlot) implements CustomPacketPayload {
        public static final Type<StateS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "possession_state"));
        public static final StreamCodec<FriendlyByteBuf, StateS2C> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, StateS2C::active,
                ByteBufCodecs.INT, StateS2C::targetEntityId,
                UUIDUtil.STREAM_CODEC, StateS2C::targetUuid,
                ByteBufCodecs.INT, StateS2C::lockedWandSlot,
                StateS2C::new
        );
        private static boolean registered = false;

        public static StateS2C inactive() {
            return new StateS2C(false, -1, new UUID(0L, 0L), -1);
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playS2C().register(ID, CODEC);
                registered = true;
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    public record VisualStateS2C(boolean sprinting, boolean sneaking, boolean using, InteractionHand activeHand) implements CustomPacketPayload {
        public static final Type<VisualStateS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "possession_visual_state"));
        public static final StreamCodec<FriendlyByteBuf, VisualStateS2C> CODEC = StreamCodec.of(
                VisualStateS2C::write,
                VisualStateS2C::read
        );
        private static boolean registered = false;

        private static void write(FriendlyByteBuf buf, VisualStateS2C packet) {
            buf.writeBoolean(packet.sprinting());
            buf.writeBoolean(packet.sneaking());
            buf.writeBoolean(packet.using());
            buf.writeVarInt(packet.activeHand().ordinal());
        }

        private static VisualStateS2C read(FriendlyByteBuf buf) {
            boolean sprinting = buf.readBoolean();
            boolean sneaking = buf.readBoolean();
            boolean using = buf.readBoolean();
            InteractionHand hand = buf.readVarInt() == InteractionHand.OFF_HAND.ordinal() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            return new VisualStateS2C(sprinting, sneaking, using, hand);
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playS2C().register(ID, CODEC);
                registered = true;
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    public record SwingS2C(InteractionHand hand) implements CustomPacketPayload {
        public static final Type<SwingS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "possession_swing"));
        public static final StreamCodec<FriendlyByteBuf, SwingS2C> CODEC = StreamCodec.of(
                SwingS2C::write,
                SwingS2C::read
        );
        private static boolean registered = false;

        private static void write(FriendlyByteBuf buf, SwingS2C packet) {
            buf.writeVarInt(packet.hand().ordinal());
        }

        private static SwingS2C read(FriendlyByteBuf buf) {
            InteractionHand hand = buf.readVarInt() == InteractionHand.OFF_HAND.ordinal() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            return new SwingS2C(hand);
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playS2C().register(ID, CODEC);
                registered = true;
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    public record HotbarS2C(int selectedSlot, List<ItemStack> hotbar) implements CustomPacketPayload {
        public static final Type<HotbarS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "possession_hotbar"));
        public static final StreamCodec<RegistryFriendlyByteBuf, HotbarS2C> CODEC = StreamCodec.of(HotbarS2C::write, HotbarS2C::read);
        private static boolean registered = false;

        private static void write(RegistryFriendlyByteBuf buf, HotbarS2C packet) {
            buf.writeVarInt(packet.selectedSlot());
            int size = Math.min(9, packet.hotbar().size());
            buf.writeVarInt(size);
            for (int i = 0; i < size; i++) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, packet.hotbar().get(i));
            }
        }

        private static HotbarS2C read(RegistryFriendlyByteBuf buf) {
            int selectedSlot = buf.readVarInt();
            int size = Math.max(0, Math.min(9, buf.readVarInt()));
            List<ItemStack> hotbar = new ArrayList<>(9);
            for (int i = 0; i < size; i++) {
                hotbar.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
            }
            while (hotbar.size() < 9) {
                hotbar.add(ItemStack.EMPTY);
            }
            return new HotbarS2C(selectedSlot, hotbar);
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playS2C().register(ID, CODEC);
                registered = true;
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    public record InventoryS2C(int selectedSlot, List<ItemStack> stacks) implements CustomPacketPayload {
        public static final int MAX_SLOTS = 43;
        public static final Type<InventoryS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "possession_inventory"));
        public static final StreamCodec<RegistryFriendlyByteBuf, InventoryS2C> CODEC = StreamCodec.of(InventoryS2C::write, InventoryS2C::read);
        private static boolean registered = false;

        private static void write(RegistryFriendlyByteBuf buf, InventoryS2C packet) {
            buf.writeVarInt(packet.selectedSlot());
            int size = Math.min(MAX_SLOTS, packet.stacks().size());
            buf.writeVarInt(size);
            for (int i = 0; i < size; i++) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, packet.stacks().get(i));
            }
        }

        private static InventoryS2C read(RegistryFriendlyByteBuf buf) {
            int selectedSlot = buf.readVarInt();
            int size = Math.max(0, Math.min(MAX_SLOTS, buf.readVarInt()));
            List<ItemStack> stacks = new ArrayList<>(MAX_SLOTS);
            for (int i = 0; i < size; i++) {
                stacks.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
            }
            while (stacks.size() < MAX_SLOTS) {
                stacks.add(ItemStack.EMPTY);
            }
            return new InventoryS2C(selectedSlot, stacks);
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playS2C().register(ID, CODEC);
                registered = true;
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

}
