package com.kuilunfuzhe.monvhua.network.hot_backpack_save;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.UUID;

public final class HotBackpackPackets {
    public static final int MAX_JSON_LENGTH = 8 * 1024 * 1024;

    private HotBackpackPackets() {
    }

    public static void registerS2C() {
        StateS2C.register();
    }

    public static void registerC2S() {
        RequestStateC2S.register();
        SaveSpecialPlayersC2S.register();
        SaveAllPlayersC2S.register();
        ApplySnapshotC2S.register();
        ApplySnapshotToSelfC2S.register();
        UndoApplyC2S.register();
        EditPreviewSlotC2S.register();
        EditOwnSlotC2S.register();
    }

    public record StateS2C(String json) implements CustomPacketPayload {
        public static final Type<StateS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "hot_backpack_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, StateS2C> CODEC = StreamCodec.ofMember(StateS2C::write, StateS2C::new);
        private static boolean registered;

        private StateS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readUtf(MAX_JSON_LENGTH));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(json, MAX_JSON_LENGTH);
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

    public record RequestStateC2S() implements CustomPacketPayload {
        public static final Type<RequestStateC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "request_hot_backpack_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestStateC2S> CODEC = StreamCodec.unit(new RequestStateC2S());
        private static boolean registered;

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

    public record SaveSpecialPlayersC2S() implements CustomPacketPayload {
        public static final Type<SaveSpecialPlayersC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "save_hot_backpack_special_players"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SaveSpecialPlayersC2S> CODEC = StreamCodec.unit(new SaveSpecialPlayersC2S());
        private static boolean registered;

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

    public record SaveAllPlayersC2S() implements CustomPacketPayload {
        public static final Type<SaveAllPlayersC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "save_hot_backpack_all_players"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SaveAllPlayersC2S> CODEC = StreamCodec.unit(new SaveAllPlayersC2S());
        private static boolean registered;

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

    public record ApplySnapshotC2S(UUID sourceUuid, long timestamp, UUID targetUuid) implements CustomPacketPayload {
        public static final Type<ApplySnapshotC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "apply_hot_backpack_snapshot"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ApplySnapshotC2S> CODEC = StreamCodec.ofMember(ApplySnapshotC2S::write, ApplySnapshotC2S::new);
        private static boolean registered;

        private ApplySnapshotC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readLong(), buf.readUUID());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(sourceUuid);
            buf.writeLong(timestamp);
            buf.writeUUID(targetUuid);
        }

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

    public record ApplySnapshotToSelfC2S(UUID sourceUuid, long timestamp) implements CustomPacketPayload {
        public static final Type<ApplySnapshotToSelfC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "apply_hot_backpack_snapshot_self"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ApplySnapshotToSelfC2S> CODEC = StreamCodec.ofMember(ApplySnapshotToSelfC2S::write, ApplySnapshotToSelfC2S::new);
        private static boolean registered;

        private ApplySnapshotToSelfC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readLong());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(sourceUuid);
            buf.writeLong(timestamp);
        }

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

    public record UndoApplyC2S(UUID targetUuid) implements CustomPacketPayload {
        public static final Type<UndoApplyC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "undo_hot_backpack_apply"));
        public static final StreamCodec<RegistryFriendlyByteBuf, UndoApplyC2S> CODEC = StreamCodec.ofMember(UndoApplyC2S::write, UndoApplyC2S::new);
        private static boolean registered;

        private UndoApplyC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(targetUuid);
        }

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

    public record EditPreviewSlotC2S(UUID sourceUuid, long timestamp, int slot, String itemNbtJson) implements CustomPacketPayload {
        public static final Type<EditPreviewSlotC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "edit_hot_backpack_preview_slot"));
        public static final StreamCodec<RegistryFriendlyByteBuf, EditPreviewSlotC2S> CODEC = StreamCodec.ofMember(EditPreviewSlotC2S::write, EditPreviewSlotC2S::new);
        private static boolean registered;

        private EditPreviewSlotC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readLong(), buf.readVarInt(), buf.readUtf(MAX_JSON_LENGTH));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(sourceUuid);
            buf.writeLong(timestamp);
            buf.writeVarInt(slot);
            buf.writeUtf(itemNbtJson == null ? "" : itemNbtJson, MAX_JSON_LENGTH);
        }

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

    public record EditOwnSlotC2S(int slot, String itemNbtJson) implements CustomPacketPayload {
        public static final Type<EditOwnSlotC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "edit_hot_backpack_own_slot"));
        public static final StreamCodec<RegistryFriendlyByteBuf, EditOwnSlotC2S> CODEC = StreamCodec.ofMember(EditOwnSlotC2S::write, EditOwnSlotC2S::new);
        private static boolean registered;

        private EditOwnSlotC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readUtf(MAX_JSON_LENGTH));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(slot);
            buf.writeUtf(itemNbtJson == null ? "" : itemNbtJson, MAX_JSON_LENGTH);
        }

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
}
