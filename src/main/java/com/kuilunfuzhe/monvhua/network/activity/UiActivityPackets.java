package com.kuilunfuzhe.monvhua.network.activity;

import com.kuilunfuzhe.monvhua.features.activity.UiActivityBubbleSize;
import com.kuilunfuzhe.monvhua.features.activity.UiActivityBubbleStyle;
import com.kuilunfuzhe.monvhua.features.activity.UiActivityBubbleAvatarCatalog;
import com.kuilunfuzhe.monvhua.features.activity.UiActivityBubbleAvatarLayout;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.UUID;
import java.util.LinkedHashMap;
import java.util.Map;

public final class UiActivityPackets {
    private UiActivityPackets() {
    }

    public static void registerC2S() {
        StateC2S.register();
        AvatarLayoutRequestC2S.register();
        AvatarLayoutUpdateC2S.register();
        BubbleStyleUpdateC2S.register();
    }

    public static void registerS2C() {
        StateS2C.register();
        BubbleSizeS2C.register();
        BubbleStyleS2C.register();
        AvatarS2C.register();
        AvatarLayoutStateS2C.register();
    }

    public enum Activity {
        NONE(0),
        CHAT(1),
        INVENTORY(2),
        WRITING(3),
        TRANSIENT(4),
        CONTAINER_SCENE(5);

        private final int id;

        Activity(int id) {
            this.id = id;
        }

        public int id() {
            return id;
        }

        public static Activity fromId(int id) {
            return switch (id) {
                case 1 -> CHAT;
                case 2 -> INVENTORY;
                case 3 -> WRITING;
                case 4 -> TRANSIENT;
                case 5 -> CONTAINER_SCENE;
                default -> NONE;
            };
        }
    }

    public record StateC2S(Activity activity, int contentId) implements CustomPacketPayload {
        public static final Type<StateC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "ui_activity_state_c2s"));
        public static final StreamCodec<RegistryFriendlyByteBuf, StateC2S> CODEC =
                StreamCodec.ofMember(StateC2S::write, StateC2S::new);
        private static boolean registered;

        public StateC2S {
            activity = activity == null ? Activity.NONE : activity;
            contentId = Math.max(0, contentId);
        }

        private StateC2S(RegistryFriendlyByteBuf buf) {
            this(Activity.fromId(buf.readUnsignedByte()), buf.readVarInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeByte(activity.id());
            buf.writeVarInt(contentId);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        private static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record StateS2C(UUID playerUuid, Activity activity, long shownAtGameTime,
                           long effectStartedAtGameTime, int contentId)
            implements CustomPacketPayload {
        public static final Type<StateS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "ui_activity_state_s2c"));
        public static final StreamCodec<RegistryFriendlyByteBuf, StateS2C> CODEC =
                StreamCodec.ofMember(StateS2C::write, StateS2C::new);
        private static boolean registered;

        public StateS2C {
            activity = activity == null ? Activity.NONE : activity;
            contentId = Math.max(0, contentId);
        }

        private StateS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), Activity.fromId(buf.readUnsignedByte()), buf.readLong(), buf.readLong(), buf.readVarInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(playerUuid);
            buf.writeByte(activity.id());
            buf.writeLong(shownAtGameTime);
            buf.writeLong(effectStartedAtGameTime);
            buf.writeVarInt(contentId);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        private static void register() {
            if (!registered) {
                PayloadTypeRegistry.playS2C().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record BubbleSizeS2C(float multiplier) implements CustomPacketPayload {
        public static final Type<BubbleSizeS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "ui_activity_bubble_size_s2c"));
        public static final StreamCodec<RegistryFriendlyByteBuf, BubbleSizeS2C> CODEC =
                StreamCodec.ofMember(BubbleSizeS2C::write, BubbleSizeS2C::new);
        private static boolean registered;

        public BubbleSizeS2C {
            multiplier = UiActivityBubbleSize.sanitize(multiplier);
        }

        private BubbleSizeS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readFloat());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeFloat(multiplier);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        private static void register() {
            if (!registered) {
                PayloadTypeRegistry.playS2C().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record BubbleStyleS2C(int styleId) implements CustomPacketPayload {
        public static final Type<BubbleStyleS2C> ID = new Type<>(
                ResourceLocation.fromNamespaceAndPath("monvhua", "ui_activity_bubble_style_s2c"));
        public static final StreamCodec<RegistryFriendlyByteBuf, BubbleStyleS2C> CODEC =
                StreamCodec.ofMember(BubbleStyleS2C::write, BubbleStyleS2C::new);
        private static boolean registered;

        public BubbleStyleS2C {
            styleId = UiActivityBubbleStyle.fromId(styleId).ordinal();
        }

        private BubbleStyleS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readUnsignedByte());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeByte(styleId);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        private static void register() {
            if (!registered) {
                PayloadTypeRegistry.playS2C().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record AvatarS2C(UUID playerUuid, int avatarId) implements CustomPacketPayload {
        public static final Type<AvatarS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "ui_activity_avatar_s2c"));
        public static final StreamCodec<RegistryFriendlyByteBuf, AvatarS2C> CODEC =
                StreamCodec.ofMember(AvatarS2C::write, AvatarS2C::new);
        private static boolean registered;

        public AvatarS2C {
            avatarId = UiActivityBubbleAvatarCatalog.key(avatarId).isEmpty()
                    ? UiActivityBubbleAvatarCatalog.NONE : avatarId;
        }

        private AvatarS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readVarInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(playerUuid);
            buf.writeVarInt(avatarId);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return ID; }

        private static void register() {
            if (!registered) {
                PayloadTypeRegistry.playS2C().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record AvatarLayoutRequestC2S() implements CustomPacketPayload {
        public static final Type<AvatarLayoutRequestC2S> ID = new Type<>(
                ResourceLocation.fromNamespaceAndPath("monvhua", "ui_activity_avatar_layout_request_c2s"));
        public static final StreamCodec<RegistryFriendlyByteBuf, AvatarLayoutRequestC2S> CODEC =
                StreamCodec.ofMember((packet, buf) -> {}, buf -> new AvatarLayoutRequestC2S());
        private static boolean registered;

        @Override
        public Type<? extends CustomPacketPayload> type() { return ID; }

        private static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record AvatarLayoutUpdateC2S(int avatarId, float centerX, float centerY, float scale)
            implements CustomPacketPayload {
        public static final Type<AvatarLayoutUpdateC2S> ID = new Type<>(
                ResourceLocation.fromNamespaceAndPath("monvhua", "ui_activity_avatar_layout_update_c2s"));
        public static final StreamCodec<RegistryFriendlyByteBuf, AvatarLayoutUpdateC2S> CODEC =
                StreamCodec.ofMember(AvatarLayoutUpdateC2S::write, AvatarLayoutUpdateC2S::new);
        private static boolean registered;

        public AvatarLayoutUpdateC2S {
            centerX = finite(centerX);
            centerY = finite(centerY);
            scale = finite(scale);
        }

        private AvatarLayoutUpdateC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readFloat());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(avatarId);
            buf.writeFloat(centerX);
            buf.writeFloat(centerY);
            buf.writeFloat(scale);
        }

        private static float finite(float value) { return Float.isFinite(value) ? value : 0.0F; }

        @Override
        public Type<? extends CustomPacketPayload> type() { return ID; }

        private static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record AvatarLayoutStateS2C(Map<Integer, UiActivityBubbleAvatarLayout> layouts)
            implements CustomPacketPayload {
        public static final Type<AvatarLayoutStateS2C> ID = new Type<>(
                ResourceLocation.fromNamespaceAndPath("monvhua", "ui_activity_avatar_layout_state_s2c"));
        public static final StreamCodec<RegistryFriendlyByteBuf, AvatarLayoutStateS2C> CODEC =
                StreamCodec.ofMember(AvatarLayoutStateS2C::write, AvatarLayoutStateS2C::new);
        private static boolean registered;

        public AvatarLayoutStateS2C {
            Map<Integer, UiActivityBubbleAvatarLayout> copy = new LinkedHashMap<>();
            if (layouts != null) {
                layouts.forEach((id, layout) -> {
                    if (layout != null && UiActivityBubbleAvatarCatalog.key(id) != null
                            && !UiActivityBubbleAvatarCatalog.key(id).isEmpty()) {
                        copy.put(id, UiActivityBubbleAvatarLayout.sanitize(
                                layout.centerX(), layout.centerY(), layout.scale(), id));
                    }
                });
            }
            layouts = Map.copyOf(copy);
        }

        private AvatarLayoutStateS2C(RegistryFriendlyByteBuf buf) {
            this(readLayouts(buf));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            // The catalog is data-driven; keep the cap well above the normal
            // list size so newly added avatars are not silently omitted.
            int count = Math.min(layouts.size(), 128);
            buf.writeVarInt(count);
            int written = 0;
            for (Map.Entry<Integer, UiActivityBubbleAvatarLayout> entry : layouts.entrySet()) {
                if (written++ >= count) break;
                buf.writeVarInt(entry.getKey());
                UiActivityBubbleAvatarLayout layout = entry.getValue();
                buf.writeFloat(layout.centerX());
                buf.writeFloat(layout.centerY());
                buf.writeFloat(layout.scale());
            }
        }

        private static Map<Integer, UiActivityBubbleAvatarLayout> readLayouts(RegistryFriendlyByteBuf buf) {
            int count = Math.min(buf.readVarInt(), 128);
            Map<Integer, UiActivityBubbleAvatarLayout> result = new LinkedHashMap<>();
            for (int i = 0; i < count; i++) {
                int id = buf.readVarInt();
                float x = buf.readFloat();
                float y = buf.readFloat();
                float scale = buf.readFloat();
                if (!UiActivityBubbleAvatarCatalog.key(id).isEmpty()) {
                    result.put(id, UiActivityBubbleAvatarLayout.sanitize(x, y, scale, id));
                }
            }
            return result;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return ID; }

        private static void register() {
            if (!registered) {
                PayloadTypeRegistry.playS2C().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record BubbleStyleUpdateC2S(int styleId) implements CustomPacketPayload {
        public static final Type<BubbleStyleUpdateC2S> ID = new Type<>(
                ResourceLocation.fromNamespaceAndPath("monvhua", "ui_activity_bubble_style_update_c2s"));
        public static final StreamCodec<RegistryFriendlyByteBuf, BubbleStyleUpdateC2S> CODEC =
                StreamCodec.ofMember(BubbleStyleUpdateC2S::write, BubbleStyleUpdateC2S::new);
        private static boolean registered;

        public BubbleStyleUpdateC2S {
            styleId = UiActivityBubbleStyle.fromId(styleId).ordinal();
        }

        private BubbleStyleUpdateC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readUnsignedByte());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeByte(styleId);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return ID; }

        private static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }
    }
}
