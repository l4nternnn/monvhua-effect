package com.kuilunfuzhe.monvhua.network.action;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import java.util.List;

public final class ActionPackets {
    private ActionPackets() {
    }

    public static void registerC2S() {
        RequestActionsConfigC2S.register();
        UpdateActionsConfigC2S.register();
        PreviewActionC2S.register();
        PreviewTimelineC2S.register();
        TimelineControlC2S.register();
        ListActionFilesC2S.register();
        LoadActionFileC2S.register();
    }

    public static void registerS2C() {
        ActionsConfigS2C.register();
        ActionFilesListS2C.register();
        PreviewResultS2C.register();
        PreviewTimelineResultS2C.register();
        TimelineStateS2C.register();
        ActionPoseS2C.register();
    }

    public record ActionFilesListS2C(List<String> files) implements CustomPacketPayload {
        public static final Type<ActionFilesListS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "action_files_list"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ActionFilesListS2C> CODEC = StreamCodec.ofMember(ActionFilesListS2C::write, ActionFilesListS2C::new);
        private static boolean registered = false;

        private ActionFilesListS2C(RegistryFriendlyByteBuf buf) {
            this(new ArrayList<>());
            int count = buf.readVarInt();
            for (int i = 0; i < count; i++) files.add(buf.readUtf());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(files.size());
            for (String f : files) buf.writeUtf(f);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playS2C().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record ActionPoseS2C(int entityId, float[] poseValues, int durationTicks) implements CustomPacketPayload {
        public static final Type<ActionPoseS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "action_pose"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ActionPoseS2C> CODEC = StreamCodec.ofMember(
                ActionPoseS2C::write, ActionPoseS2C::new);
        private static boolean registered = false;

        public ActionPoseS2C {
            poseValues = normalize(poseValues);
        }

        private ActionPoseS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt(), readPose(buf), buf.readVarInt());
        }

        private static float[] readPose(RegistryFriendlyByteBuf buf) {
            float[] values = new float[18];
            for (int i = 0; i < values.length; i++) {
                values[i] = buf.readFloat();
            }
            return values;
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(entityId);
            for (float value : poseValues) {
                buf.writeFloat(value);
            }
            buf.writeVarInt(durationTicks);
        }

        private static float[] normalize(float[] values) {
            float[] normalized = new float[18];
            if (values != null) {
                System.arraycopy(values, 0, normalized, 0, Math.min(values.length, normalized.length));
            }
            return normalized;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playS2C().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record ActionsConfigS2C(String json) implements CustomPacketPayload {
        public static final Type<ActionsConfigS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "actions_config_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ActionsConfigS2C> CODEC = StreamCodec.ofMember(ActionsConfigS2C::write, ActionsConfigS2C::new);
        private static boolean registered = false;

        private ActionsConfigS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readUtf());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(json);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playS2C().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record ListActionFilesC2S() implements CustomPacketPayload {
        public static final Type<ListActionFilesC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "list_action_files"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ListActionFilesC2S> CODEC = StreamCodec.unit(new ListActionFilesC2S());
        private static boolean registered = false;

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record LoadActionFileC2S(String filename) implements CustomPacketPayload {
        public static final Type<LoadActionFileC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "load_action_file"));
        public static final StreamCodec<RegistryFriendlyByteBuf, LoadActionFileC2S> CODEC = StreamCodec.ofMember(LoadActionFileC2S::write, LoadActionFileC2S::new);
        private static boolean registered = false;

        private LoadActionFileC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readUtf());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(filename);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record PreviewActionC2S(String actionJson) implements CustomPacketPayload {
        public static final Type<PreviewActionC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "preview_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PreviewActionC2S> CODEC = StreamCodec.ofMember(PreviewActionC2S::write, PreviewActionC2S::new);
        private static boolean registered = false;

        private PreviewActionC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readUtf());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(actionJson);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record PreviewResultS2C(String actionId, String previewText) implements CustomPacketPayload {
        public static final Type<PreviewResultS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "preview_result"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PreviewResultS2C> CODEC = StreamCodec.ofMember(PreviewResultS2C::write, PreviewResultS2C::new);
        private static boolean registered = false;

        private PreviewResultS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readUtf(), buf.readUtf());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(actionId);
            buf.writeUtf(previewText);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playS2C().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record PreviewTimelineC2S() implements CustomPacketPayload {
        public static final Type<PreviewTimelineC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "preview_timeline"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PreviewTimelineC2S> CODEC = StreamCodec.unit(new PreviewTimelineC2S());
        private static boolean registered = false;

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record PreviewTimelineResultS2C(List<PreviewEntry> entries) implements CustomPacketPayload {
        public record PreviewEntry(int second, String actionId, String previewText, String actionType) {
        }

        public static final Type<PreviewTimelineResultS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "preview_timeline_result"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PreviewTimelineResultS2C> CODEC = StreamCodec.ofMember(
                PreviewTimelineResultS2C::write, PreviewTimelineResultS2C::new);
        private static boolean registered = false;

        private PreviewTimelineResultS2C(RegistryFriendlyByteBuf buf) {
            this(readEntries(buf));
        }

        private static List<PreviewEntry> readEntries(RegistryFriendlyByteBuf buf) {
            int size = buf.readVarInt();
            List<PreviewEntry> list = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                list.add(new PreviewEntry(buf.readVarInt(), buf.readUtf(), buf.readUtf(), buf.readUtf()));
            }
            return list;
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(entries.size());
            for (PreviewEntry e : entries) {
                buf.writeVarInt(e.second);
                buf.writeUtf(e.actionId);
                buf.writeUtf(e.previewText);
                buf.writeUtf(e.actionType);
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playS2C().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record RequestActionsConfigC2S() implements CustomPacketPayload {
        public static final Type<RequestActionsConfigC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "request_actions_config"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestActionsConfigC2S> CODEC = StreamCodec.unit(new RequestActionsConfigC2S());
        private static boolean registered = false;

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record TimelineControlC2S(String action, int second, String actionId) implements CustomPacketPayload {
        public static final Type<TimelineControlC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "timeline_control"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TimelineControlC2S> CODEC = StreamCodec.ofMember(
                TimelineControlC2S::write, TimelineControlC2S::new);
        private static boolean registered = false;

        private TimelineControlC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readUtf(), buf.readVarInt(), buf.readUtf());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(action);
            buf.writeVarInt(second);
            buf.writeUtf(actionId != null ? actionId : "");
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record TimelineStateS2C(int currentSecond, boolean running, boolean paused, boolean loop, int totalSeconds) implements CustomPacketPayload {
        public static final Type<TimelineStateS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "timeline_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TimelineStateS2C> CODEC = StreamCodec.ofMember(
                TimelineStateS2C::write, TimelineStateS2C::new);
        private static boolean registered = false;

        private TimelineStateS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readVarInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(currentSecond);
            buf.writeBoolean(running);
            buf.writeBoolean(paused);
            buf.writeBoolean(loop);
            buf.writeVarInt(totalSeconds);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playS2C().register(ID, CODEC);
                registered = true;
            }
        }
    }

    public record UpdateActionsConfigC2S(String json) implements CustomPacketPayload {
        public static final Type<UpdateActionsConfigC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath("monvhua", "update_actions_config"));
        public static final StreamCodec<RegistryFriendlyByteBuf, UpdateActionsConfigC2S> CODEC = StreamCodec.ofMember(UpdateActionsConfigC2S::write, UpdateActionsConfigC2S::new);
        private static boolean registered = false;

        private UpdateActionsConfigC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readUtf());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(json);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }

        public static void register() {
            if (!registered) {
                PayloadTypeRegistry.playC2S().register(ID, CODEC);
                registered = true;
            }
        }
    }
}
