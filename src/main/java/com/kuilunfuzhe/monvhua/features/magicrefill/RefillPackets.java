package com.kuilunfuzhe.monvhua.features.magicrefill;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public final class RefillPackets {
    public static final String COMMAND = "magic";
    public static final String TEXT = "magic_refill.monvhua.";
    public static final int MAX_TAG = RefillStore.MAX_TAG;
    public static final int MAX_ITEM_ID = RefillStore.MAX_ITEM_ID;

    public enum Action { READ, SAVE, DELETE }

    public enum Result {
        LOADED, SAVED, DELETED, LOADING, READ_FAILED, SAVE_FAILED, BUSY,
        STALE, DENIED, INVALID_TAG, INVALID_ITEM, DUPLICATE_TAG, LIMIT
    }

    public record Row(String tag, String itemId, boolean available) {}

    public record Request(int id, long revision, Action action, int index, String tag, String itemId)
            implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "magic_refill_request"));
        static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.ofMember(Request::write, Request::new);

        private Request(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readVarLong(), buf.readEnum(Action.class), buf.readVarInt(),
                    buf.readUtf(RefillStore.MAX_TAG), buf.readUtf(RefillStore.MAX_ITEM_ID));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(id);
            buf.writeVarLong(revision);
            buf.writeEnum(action);
            buf.writeVarInt(index);
            buf.writeUtf(tag, RefillStore.MAX_TAG);
            buf.writeUtf(itemId, RefillStore.MAX_ITEM_ID);
        }

        @Override public Type<Request> type() { return TYPE; }
    }

    public record State(int id, long revision, boolean editable, Result result, List<Row> rows)
            implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "magic_refill_state"));
        static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.ofMember(State::write, State::new);

        public State {
            rows = List.copyOf(rows);
        }

        private State(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readVarLong(), buf.readBoolean(), buf.readEnum(Result.class), readRows(buf));
        }

        private static List<Row> readRows(RegistryFriendlyByteBuf buf) {
            int count = buf.readVarInt();
            if (count < 0 || count > RefillStore.MAX_RULES) throw new IllegalArgumentException("Invalid refill rule count");
            var rows = new ArrayList<Row>(count);
            for (int i = 0; i < count; i++) {
                rows.add(new Row(buf.readUtf(RefillStore.MAX_TAG), buf.readUtf(RefillStore.MAX_ITEM_ID), buf.readBoolean()));
            }
            return rows;
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(id);
            buf.writeVarLong(revision);
            buf.writeBoolean(editable);
            buf.writeEnum(result);
            buf.writeVarInt(rows.size());
            for (var row : rows) {
                buf.writeUtf(row.tag(), RefillStore.MAX_TAG);
                buf.writeUtf(row.itemId(), RefillStore.MAX_ITEM_ID);
                buf.writeBoolean(row.available());
            }
        }

        @Override public Type<State> type() { return TYPE; }
    }

    static void register() {
        PayloadTypeRegistry.playC2S().register(Request.TYPE, Request.CODEC);
        PayloadTypeRegistry.playS2C().register(State.TYPE, State.CODEC);
    }
}
