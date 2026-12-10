package com.kuilunfuzhe.monvhua.network.evil_eyes;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;

public final class EvilEyesPackets {
    private EvilEyesPackets() {
    }

    public static void registerC2S() {
        MarkEntityC2S.register();
        UnmarkEntityC2S.register();
        SelectView.register();
        ClairvoyanceUiStateC2S.register();
        ExitViewC2S.register();
        PlaceParrotC2S.register();
        AnchorDestroyC2S.register();
        RequestAnchorListC2S.register();
        DeleteSignedItemC2S.register();
        ClearUnmarkCooldownC2S.register();
        WallEyeInteractC2S.register();
    }

    public static void registerS2C() {
        ClairvoyanceEnergyS2C.register();
        OpenUIS2C.register();
        ViewModeS2C.register();
        ViewLogicS2C.register();
        EntityMarkedS2C.register();
        ClairvoyanceGazeAlertS2C.register();
        SelectView.register();
        ForceExitViewS2C.register();
        AnchorParticleS2C.register();
        AnchorListS2C.register();
        SignedItemListS2C.register();
        UnmarkCooldownS2C.register();
        ExplosionParticleS2C.register();
        WallEyeHighlightS2C.register();
        WallEyePackets.register();
    }

    public record WallEyeInteractC2S(UUID eyeId) implements CustomPacketPayload {
        public static final Type<WallEyeInteractC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "wall_eye_interact"));
        public static final StreamCodec<RegistryFriendlyByteBuf, WallEyeInteractC2S> CODEC = StreamCodec.ofMember(
                (packet, buf) -> buf.writeUUID(packet.eyeId), buf -> new WallEyeInteractC2S(buf.readUUID()));
        private static boolean registered;
        public static void register() { if (!registered) { PayloadTypeRegistry.playC2S().register(ID, CODEC); registered = true; } }
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    public record WallEyeHighlightS2C(UUID entityId, boolean visible) implements CustomPacketPayload {
        public static final Type<WallEyeHighlightS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "wall_eye_highlight"));
        public static final StreamCodec<RegistryFriendlyByteBuf, WallEyeHighlightS2C> CODEC = StreamCodec.ofMember(
                (packet, buf) -> { buf.writeUUID(packet.entityId); buf.writeBoolean(packet.visible); },
                buf -> new WallEyeHighlightS2C(buf.readUUID(), buf.readBoolean()));
        private static boolean registered;
        public static void register() { if (!registered) { PayloadTypeRegistry.playS2C().register(ID, CODEC); registered = true; } }
        @Override public Type<? extends CustomPacketPayload> type() { return ID; }
    }

    public record RequestAnchorListC2S() implements CustomPacketPayload {
        public static final Type<RequestAnchorListC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "request_anchor_list"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestAnchorListC2S> CODEC =
                StreamCodec.unit(new RequestAnchorListC2S());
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

    public record AnchorListS2C(boolean clear, UUID standId, Vec3 pos, String label) implements CustomPacketPayload {
        public static final Type<AnchorListS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "anchor_list"));
        public static final StreamCodec<RegistryFriendlyByteBuf, AnchorListS2C> CODEC = StreamCodec.ofMember(
                (packet, buf) -> {
                    buf.writeBoolean(packet.clear);
                    buf.writeUUID(packet.standId);
                    buf.writeDouble(packet.pos.x);
                    buf.writeDouble(packet.pos.y);
                    buf.writeDouble(packet.pos.z);
                    buf.writeUtf(packet.label == null ? "" : packet.label);
                },
                buf -> new AnchorListS2C(buf.readBoolean(), buf.readUUID(),
                        new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readUtf())
        );
        private static boolean registered = false;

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

    public record SignedItemListS2C(boolean clear, UUID itemId, String label) implements CustomPacketPayload {
        public static final Type<SignedItemListS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "signed_item_list"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SignedItemListS2C> CODEC = StreamCodec.ofMember(
                (packet, buf) -> {
                    buf.writeBoolean(packet.clear);
                    buf.writeUUID(packet.itemId);
                    buf.writeUtf(packet.label == null ? "" : packet.label);
                },
                buf -> new SignedItemListS2C(buf.readBoolean(), buf.readUUID(), buf.readUtf())
        );
        private static boolean registered = false;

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

    public record UnmarkCooldownS2C(boolean clear, UUID entityUuid, String entityName, int remainingTicks) implements CustomPacketPayload {
        public static final Type<UnmarkCooldownS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "unmark_cooldown"));
        public static final StreamCodec<RegistryFriendlyByteBuf, UnmarkCooldownS2C> CODEC = StreamCodec.ofMember(
                (packet, buf) -> {
                    buf.writeBoolean(packet.clear);
                    buf.writeUUID(packet.entityUuid);
                    buf.writeUtf(packet.entityName == null ? "" : packet.entityName);
                    buf.writeInt(packet.remainingTicks);
                },
                buf -> new UnmarkCooldownS2C(buf.readBoolean(), buf.readUUID(), buf.readUtf(), buf.readInt())
        );
        private static boolean registered = false;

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

    public record AnchorDestroyC2S(UUID standId) implements CustomPacketPayload {
        public static final Type<AnchorDestroyC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "anchor_destroy"));
        public static final StreamCodec<RegistryFriendlyByteBuf, AnchorDestroyC2S> CODEC = StreamCodec.ofMember(
                (packet, buf) -> buf.writeUUID(packet.standId),
                buf -> new AnchorDestroyC2S(buf.readUUID())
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

    public record AnchorParticleS2C(UUID standId, Vec3 pos, int particleType) implements CustomPacketPayload {
        public static final Type<AnchorParticleS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "anchor_particle"));
        public static final StreamCodec<RegistryFriendlyByteBuf, AnchorParticleS2C> CODEC = StreamCodec.ofMember(
                (packet, buf) -> {
                    buf.writeUUID(packet.standId);
                    buf.writeDouble(packet.pos.x);
                    buf.writeDouble(packet.pos.y);
                    buf.writeDouble(packet.pos.z);
                    buf.writeInt(packet.particleType);
                },
                buf -> new AnchorParticleS2C(buf.readUUID(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()), buf.readInt())
        );
        private static boolean registered = false;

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

    public record EntityMarkedS2C(UUID entityUuid, String entityName, String entityTag) implements CustomPacketPayload {
        public static final Type<EntityMarkedS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "entity_marked"));
        public static final StreamCodec<RegistryFriendlyByteBuf, EntityMarkedS2C> CODEC = StreamCodec.ofMember(EntityMarkedS2C::write, EntityMarkedS2C::new);
        private static boolean registered = false;

        public EntityMarkedS2C(UUID entityUuid, String entityName) {
            this(entityUuid, entityName, "");
        }

        private EntityMarkedS2C(RegistryFriendlyByteBuf buf) {
            this(UUID.fromString(buf.readUtf()), buf.readUtf(), buf.readUtf());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(entityUuid.toString());
            buf.writeUtf(entityName == null ? "" : entityName);
            buf.writeUtf(entityTag == null ? "" : entityTag);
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

    public record ExitViewC2S() implements CustomPacketPayload {
        public static final Type<ExitViewC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "exit_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ExitViewC2S> CODEC = StreamCodec.unit(new ExitViewC2S());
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

    public record ExplosionParticleS2C(Vec3 pos) implements CustomPacketPayload {
        public static final Type<ExplosionParticleS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "explosion_particle"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ExplosionParticleS2C> CODEC = StreamCodec.ofMember(
                (packet, buf) -> {
                    buf.writeDouble(packet.pos.x);
                    buf.writeDouble(packet.pos.y);
                    buf.writeDouble(packet.pos.z);
                },
                buf -> new ExplosionParticleS2C(new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()))
        );
        private static boolean registered = false;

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

    public record ForceExitViewS2C() implements CustomPacketPayload {
        public static final Type<ForceExitViewS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "force_exit_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ForceExitViewS2C> CODEC = StreamCodec.unit(new ForceExitViewS2C());
        private static boolean registered = false;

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

    public record DeleteSignedItemC2S(UUID itemId) implements CustomPacketPayload {
        public static final Type<DeleteSignedItemC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "delete_signed_item"));
        public static final StreamCodec<RegistryFriendlyByteBuf, DeleteSignedItemC2S> CODEC = StreamCodec.ofMember(
                (packet, buf) -> buf.writeUUID(packet.itemId),
                buf -> new DeleteSignedItemC2S(buf.readUUID())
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

    public record ClearUnmarkCooldownC2S(UUID entityUuid) implements CustomPacketPayload {
        public static final Type<ClearUnmarkCooldownC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "clear_unmark_cooldown"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ClearUnmarkCooldownC2S> CODEC = StreamCodec.ofMember(
                (packet, buf) -> buf.writeUUID(packet.entityUuid),
                buf -> new ClearUnmarkCooldownC2S(buf.readUUID())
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

    public record ClairvoyanceGazeAlertS2C(int alertType, String watcherName, int count, int durationTicks) implements CustomPacketPayload {
        public static final Type<ClairvoyanceGazeAlertS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "clairvoyance_gaze_alert"));
        public static final StreamCodec<FriendlyByteBuf, ClairvoyanceGazeAlertS2C> CODEC =
                StreamCodec.composite(ByteBufCodecs.INT, ClairvoyanceGazeAlertS2C::alertType,
                        ByteBufCodecs.STRING_UTF8, ClairvoyanceGazeAlertS2C::watcherName,
                        ByteBufCodecs.INT, ClairvoyanceGazeAlertS2C::count,
                        ByteBufCodecs.INT, ClairvoyanceGazeAlertS2C::durationTicks,
                        ClairvoyanceGazeAlertS2C::new);
        private static boolean registered = false;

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

    public record ClairvoyanceUiStateC2S(boolean open, int previewCount, boolean hovered, boolean expanded) implements CustomPacketPayload {
        public static final Type<ClairvoyanceUiStateC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "clairvoyance_ui_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ClairvoyanceUiStateC2S> CODEC = StreamCodec.ofMember(
                (packet, buf) -> {
                    buf.writeBoolean(packet.open);
                    buf.writeInt(packet.previewCount);
                    buf.writeBoolean(packet.hovered);
                    buf.writeBoolean(packet.expanded);
                },
                buf -> new ClairvoyanceUiStateC2S(buf.readBoolean(), buf.readInt(), buf.readBoolean(), buf.readBoolean())
        );
        private static boolean registered = false;

        public ClairvoyanceUiStateC2S(boolean open, int previewCount, boolean expanded) {
            this(open, previewCount, false, expanded);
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

    public record ClairvoyanceEnergyS2C(double currentEnergy, double maxEnergy) implements CustomPacketPayload {
        public static final Type<ClairvoyanceEnergyS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "clairvoyance_energy"));
        public static final StreamCodec<FriendlyByteBuf, ClairvoyanceEnergyS2C> CODEC =
                StreamCodec.composite(ByteBufCodecs.DOUBLE, ClairvoyanceEnergyS2C::currentEnergy,
                        ByteBufCodecs.DOUBLE, ClairvoyanceEnergyS2C::maxEnergy,
                        ClairvoyanceEnergyS2C::new);
        private static boolean registered = false;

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

    public record MarkEntityC2S(int entityId) implements CustomPacketPayload {
        public static final Type<MarkEntityC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "mark_entity"));
        public static final StreamCodec<RegistryFriendlyByteBuf, MarkEntityC2S> CODEC = StreamCodec.composite(
                ByteBufCodecs.INT, MarkEntityC2S::entityId,
                MarkEntityC2S::new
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

    public record OpenUIS2C() implements CustomPacketPayload {
        public static final Type<OpenUIS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "open_ui"));
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenUIS2C> CODEC = StreamCodec.unit(new OpenUIS2C());
        private static boolean registered = false;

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

    public record OpenUIPayload() implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<OpenUIPayload> ID = new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "open_ui"));
        public static final StreamCodec<RegistryFriendlyByteBuf, OpenUIPayload> CODEC = StreamCodec.unit(new OpenUIPayload());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    public record PlaceParrotC2S(Vec3 pos) implements CustomPacketPayload {
        public static final Type<PlaceParrotC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "place_parrot"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PlaceParrotC2S> CODEC = StreamCodec.ofMember(
                (packet, buf) -> {
                    buf.writeDouble(packet.pos.x);
                    buf.writeDouble(packet.pos.y);
                    buf.writeDouble(packet.pos.z);
                },
                buf -> new PlaceParrotC2S(new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()))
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

    public record RequestViewC2S(UUID entityUuid) implements CustomPacketPayload {
        public static final Type<RequestViewC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "request_view"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestViewC2S> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8.map(UUID::fromString, UUID::toString), RequestViewC2S::entityUuid,
                RequestViewC2S::new
        );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    public record SelectView(UUID entityUuid) implements CustomPacketPayload {
        public static final Type<SelectView> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "select_view"));
        public static final StreamCodec<FriendlyByteBuf, SelectView> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8.map(UUID::fromString, UUID::toString), SelectView::entityUuid,
                SelectView::new
        );
        private static boolean registered = false;

        public static void register() {
            if (!registered) {
                registered = true;
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                PayloadTypeRegistry.playS2C().register(ID, CODEC);
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    public record SetCameraEntityS2C(UUID cameraEntityUuid) implements CustomPacketPayload {
        public static final Type<SetCameraEntityS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "set_camera"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SetCameraEntityS2C> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8.map(UUID::fromString, UUID::toString), SetCameraEntityS2C::cameraEntityUuid,
                SetCameraEntityS2C::new
        );
        private static boolean registered = false;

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

    public record UnmarkEntityC2S(UUID entityUuid) implements CustomPacketPayload {
        public static final Type<UnmarkEntityC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "unmark_entity"));
        public static final StreamCodec<RegistryFriendlyByteBuf, UnmarkEntityC2S> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8.map(UUID::fromString, UUID::toString), UnmarkEntityC2S::entityUuid,
                UnmarkEntityC2S::new
        );
        private static boolean registered = false;

        public static void register() {
            if (!registered) {
                registered = true;
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    public record ViewModeS2C(String mode) implements CustomPacketPayload {
        public static final Type<ViewModeS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "clairvoyance_view_mode"));
        public static final StreamCodec<FriendlyByteBuf, ViewModeS2C> CODEC =
                StreamCodec.composite(ByteBufCodecs.STRING_UTF8, ViewModeS2C::mode, ViewModeS2C::new);
        private static boolean registered = false;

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

    public record ViewLogicS2C(String mode) implements CustomPacketPayload {
        public static final Type<ViewLogicS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "clairvoyance_view_logic"));
        public static final StreamCodec<FriendlyByteBuf, ViewLogicS2C> CODEC =
                StreamCodec.composite(ByteBufCodecs.STRING_UTF8, ViewLogicS2C::mode, ViewLogicS2C::new);
        private static boolean registered = false;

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
