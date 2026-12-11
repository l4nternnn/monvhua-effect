package com.kuilunfuzhe.monvhua.network.evil_eyes;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class WallEyeJournalPackets {
    private WallEyeJournalPackets() {}

    public static void register() {
        PayloadTypeRegistry.playS2C().register(View.ID, View.CODEC);
        PayloadTypeRegistry.playC2S().register(Action.ID, Action.CODEC);
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> id(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", path));
    }

    public record Row(UUID eye, BlockPos position, int kind, int seconds, int alert, BlockPos discovery,
                      BlockPos partner, Direction navigationFace) {
        public Row(UUID eye, BlockPos position, int kind, int seconds, int alert, BlockPos discovery) {
            this(eye, position, kind, seconds, alert, discovery, null, null);
        }
        public boolean trackable() { return alert != 0 && discovery != null && kind < 3; }
        public BlockPos destination() { return discovery; }
    }

    public record View(boolean open, UUID selected, List<Row> rows) implements CustomPacketPayload {
        public static final Type<View> ID = id("wall_eye_journal_v2");
        public static final StreamCodec<RegistryFriendlyByteBuf, View> CODEC = StreamCodec.ofMember(
                (p, b) -> {
                    b.writeBoolean(p.open);
                    b.writeNullable(p.selected, (buf, value) -> buf.writeUUID(value));
                    b.writeVarInt(p.rows.size());
                    for (Row row : p.rows) {
                        b.writeUUID(row.eye);
                        b.writeBlockPos(row.position);
                        b.writeByte(row.kind);
                        b.writeVarInt(row.seconds);
                        b.writeByte(row.alert);
                        b.writeNullable(row.discovery, (buf, value) -> buf.writeBlockPos(value));
                        b.writeNullable(row.partner, (buf, value) -> buf.writeBlockPos(value));
                        b.writeNullable(row.navigationFace, (buf, value) -> buf.writeEnum(value));
                    }
                }, b -> {
                    boolean open = b.readBoolean();
                    UUID selected = b.readNullable(buf -> buf.readUUID());
                    int count = b.readVarInt();
                    if (count < 0 || count > 512) throw new IllegalArgumentException("Invalid journal size");
                    var rows = new ArrayList<Row>(count);
                    for (int i = 0; i < count; i++) rows.add(new Row(b.readUUID(), b.readBlockPos(),
                            b.readUnsignedByte(), b.readVarInt(), b.readUnsignedByte(), b.readNullable(buf -> buf.readBlockPos()),
                            b.readNullable(buf -> buf.readBlockPos()), b.readNullable(buf -> buf.readEnum(Direction.class))));
                    return new View(open, selected, List.copyOf(rows));
                });
        @Override public Type<View> type() { return ID; }
    }

    public enum Operation { REFRESH, DELETE, WATCH }

    public record Action(Operation operation, UUID eye) implements CustomPacketPayload {
        public static final Type<Action> ID = id("wall_eye_journal_action");
        public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC = StreamCodec.ofMember(
                (p, b) -> { b.writeEnum(p.operation); b.writeNullable(p.eye, (buf, value) -> buf.writeUUID(value)); },
                b -> new Action(b.readEnum(Operation.class), b.readNullable(buf -> buf.readUUID())));
        @Override public Type<Action> type() { return ID; }
    }
}
