package com.kuilunfuzhe.monvhua.features.paint.network;

import com.kuilunfuzhe.monvhua.MonvhuaMod;
import com.kuilunfuzhe.monvhua.features.paint.PaintOverlayStore;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

public final class PaintOverlayPackets {
    private static final int MAX_FACE_UPDATES = 4096;
    public static final int MAX_IMPORTED_IMAGE_BYTES = 16 * 1024 * 1024;
    public static final int IMPORTED_IMAGE_CHUNK_BYTES = 64 * 1024;

    private PaintOverlayPackets() {
    }

    public static void registerS2C() {
        FullSyncS2C.register();
        FaceUpdateS2C.register();
        FaceRegionPatchS2C.register();
        PlayerPaintStrokeS2C.register();
        PlayerPaintDataS2C.register();
        ClearPlayerPaintS2C.register();
        PaintBucketCarryS2C.register();
        PaintConfigS2C.register();
        ImportedPaperImageS2C.register();
        ImportPaintPaperResultS2C.register();
        PlaceImportedPaperResultS2C.register();
    }

    public static void registerC2S() {
        BrushSettingsC2S.register();
        PaperSizeC2S.register();
        ImportPaintPaperC2S.register();
        PlaceImportedPaperC2S.register();
        PlaceImportedPaperBeginC2S.register();
        PlaceImportedPaperChunkC2S.register();
        PlaceImportedPaperCommitC2S.register();
        RequestImportedPaperImageC2S.register();
        PaintStrokeC2S.register();
        EditorPaintStrokeC2S.register();
        EditorModelPaintStrokeC2S.register();
        EditorPaperUseC2S.register();
        RestoreFaceC2S.register();
        PaintRegionPatchC2S.register();
        RestoreModelFaceC2S.register();
        ModelPaintStrokeC2S.register();
        PlayerPaintStrokeC2S.register();
        ClearPlayerPaintC2S.register();
        FillPaintBucketC2S.register();
        RefillPaintBucketC2S.register();
        LoadBrushFromBucketC2S.register();
        SelectBrushSlotC2S.register();
        StoreBrushPresetC2S.register();
        RequestPaintConfigC2S.register();
        UpdatePaintConfigC2S.register();
    }

    public record FaceData(BlockPos pos, Direction face, int[] pixels) {
        public FaceData {
            pos = pos.immutable();
            pixels = sanitizePixels(pixels);
        }

        private static FaceData read(RegistryFriendlyByteBuf buf) {
            BlockPos pos = buf.readBlockPos();
            Direction face = Direction.from3DDataValue(buf.readVarInt());
            int length = Math.max(0, buf.readVarInt());
            int[] pixels = new int[PaintOverlayStore.FACE_PIXELS];
            for (int i = 0; i < length; i++) {
                int pixel = buf.readInt();
                if (i < PaintOverlayStore.FACE_PIXELS) {
                    pixels[i] = pixel;
                }
            }
            return new FaceData(pos, face, pixels);
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeVarInt(face.get3DDataValue());
            buf.writeVarInt(PaintOverlayStore.FACE_PIXELS);
            for (int pixel : pixels) {
                buf.writeInt(pixel);
            }
        }
    }

    public record FaceRegionPatch(BlockPos pos, Direction face, int startX, int startY, int width, int height, int[] pixels) {
        private static final int MAX_PATCH_PIXELS = PaintOverlayStore.FACE_PIXELS;

        public FaceRegionPatch {
            pos = pos.immutable();
            face = face == null ? Direction.UP : face;
            startX = Mth.clamp(startX, 0, PaintOverlayStore.SIZE - 1);
            startY = Mth.clamp(startY, 0, PaintOverlayStore.SIZE - 1);
            width = Mth.clamp(width, 1, PaintOverlayStore.SIZE - startX);
            height = Mth.clamp(height, 1, PaintOverlayStore.SIZE - startY);
            int expected = Math.min(MAX_PATCH_PIXELS, width * height);
            int[] clean = new int[expected];
            if (pixels != null) {
                System.arraycopy(pixels, 0, clean, 0, Math.min(pixels.length, clean.length));
            }
            pixels = clean;
        }

        private static FaceRegionPatch read(RegistryFriendlyByteBuf buf) {
            BlockPos pos = buf.readBlockPos();
            Direction face = Direction.from3DDataValue(buf.readVarInt());
            int startX = buf.readVarInt();
            int startY = buf.readVarInt();
            int width = buf.readVarInt();
            int height = buf.readVarInt();
            int length = Math.max(0, buf.readVarInt());
            int[] pixels = new int[Math.min(length, MAX_PATCH_PIXELS)];
            for (int i = 0; i < length; i++) {
                int pixel = buf.readInt();
                if (i < pixels.length) {
                    pixels[i] = pixel;
                }
            }
            return new FaceRegionPatch(pos, face, startX, startY, width, height, pixels);
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeVarInt(face.get3DDataValue());
            buf.writeVarInt(startX);
            buf.writeVarInt(startY);
            buf.writeVarInt(width);
            buf.writeVarInt(height);
            buf.writeVarInt(pixels.length);
            for (int pixel : pixels) {
                buf.writeInt(pixel);
            }
        }
    }

    /** A bounded batch of world-paint faces. clearExisting is set only on the first snapshot batch. */
    public record FullSyncS2C(int generation, boolean clearExisting, List<FaceData> faces, List<FaceKeyData> removals) implements CustomPacketPayload {
        public static final Type<FullSyncS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_overlay_full_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, FullSyncS2C> CODEC = StreamCodec.ofMember(FullSyncS2C::write, FullSyncS2C::new);
        private static boolean registered = false;

        public FullSyncS2C {
            faces = List.copyOf(faces.size() > MAX_FACE_UPDATES ? faces.subList(0, MAX_FACE_UPDATES) : faces);
            removals = List.copyOf(removals.size() > MAX_FACE_UPDATES ? removals.subList(0, MAX_FACE_UPDATES) : removals);
        }

        private FullSyncS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readBoolean(), readFaces(buf), readFaceKeys(buf));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(generation);
            buf.writeBoolean(clearExisting);
            buf.writeVarInt(Math.min(faces.size(), MAX_FACE_UPDATES));
            for (int i = 0; i < Math.min(faces.size(), MAX_FACE_UPDATES); i++) {
                faces.get(i).write(buf);
            }
            buf.writeVarInt(Math.min(removals.size(), MAX_FACE_UPDATES));
            for (int i = 0; i < Math.min(removals.size(), MAX_FACE_UPDATES); i++) {
                removals.get(i).write(buf);
            }
        }

        private static List<FaceData> readFaces(RegistryFriendlyByteBuf buf) {
            int count = Math.min(buf.readVarInt(), MAX_FACE_UPDATES);
            List<FaceData> faces = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                faces.add(FaceData.read(buf));
            }
            return faces;
        }

        private static List<FaceKeyData> readFaceKeys(RegistryFriendlyByteBuf buf) {
            int count = Math.min(buf.readVarInt(), MAX_FACE_UPDATES);
            List<FaceKeyData> keys = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                keys.add(FaceKeyData.read(buf));
            }
            return keys;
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

    public record FaceUpdateS2C(FaceData faceData) implements CustomPacketPayload {
        public static final Type<FaceUpdateS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_overlay_face_update"));
        public static final StreamCodec<RegistryFriendlyByteBuf, FaceUpdateS2C> CODEC = StreamCodec.ofMember(FaceUpdateS2C::write, FaceUpdateS2C::new);
        private static boolean registered = false;

        private FaceUpdateS2C(RegistryFriendlyByteBuf buf) {
            this(FaceData.read(buf));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            faceData.write(buf);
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

    public record PaintBucketCarryS2C(int entityId, boolean active, boolean filled, int color) implements CustomPacketPayload {
        public static final Type<PaintBucketCarryS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_bucket_carry"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PaintBucketCarryS2C> CODEC = StreamCodec.ofMember(PaintBucketCarryS2C::write, PaintBucketCarryS2C::new);
        private static boolean registered = false;

        private PaintBucketCarryS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(entityId);
            buf.writeBoolean(active);
            buf.writeBoolean(filled);
            buf.writeInt(color);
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

    public record PaintConfigS2C(String json) implements CustomPacketPayload {
        public static final Type<PaintConfigS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_config"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PaintConfigS2C> CODEC = StreamCodec.ofMember(PaintConfigS2C::write, PaintConfigS2C::new);
        private static boolean registered = false;

        private PaintConfigS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readUtf());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(json);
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

    public record RequestPaintConfigC2S() implements CustomPacketPayload {
        public static final Type<RequestPaintConfigC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "request_paint_config"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestPaintConfigC2S> CODEC = StreamCodec.unit(new RequestPaintConfigC2S());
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

    public record UpdatePaintConfigC2S(String json) implements CustomPacketPayload {
        public static final Type<UpdatePaintConfigC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "update_paint_config"));
        public static final StreamCodec<RegistryFriendlyByteBuf, UpdatePaintConfigC2S> CODEC = StreamCodec.ofMember(UpdatePaintConfigC2S::write, UpdatePaintConfigC2S::new);
        private static boolean registered = false;

        private UpdatePaintConfigC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readUtf());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(json);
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

    public record BrushSettingsC2S(int color, int radius) implements CustomPacketPayload {
        public static final Type<BrushSettingsC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_brush_settings"));
        public static final StreamCodec<RegistryFriendlyByteBuf, BrushSettingsC2S> CODEC = StreamCodec.ofMember(BrushSettingsC2S::write, BrushSettingsC2S::new);
        private static boolean registered = false;

        private BrushSettingsC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readInt(), buf.readVarInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeInt(color);
            buf.writeVarInt(radius);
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

    public record SelectBrushSlotC2S(int slot) implements CustomPacketPayload {
        public static final Type<SelectBrushSlotC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_brush_slot"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SelectBrushSlotC2S> CODEC = StreamCodec.ofMember(SelectBrushSlotC2S::write, SelectBrushSlotC2S::new);
        private static boolean registered = false;

        public SelectBrushSlotC2S {
            slot = 0;
        }

        private SelectBrushSlotC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(slot);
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

    public record FaceRegionPatchS2C(FaceRegionPatch patch) implements CustomPacketPayload {
        public static final Type<FaceRegionPatchS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_region_patch_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, FaceRegionPatchS2C> CODEC = StreamCodec.ofMember(FaceRegionPatchS2C::write, FaceRegionPatchS2C::new);
        private static boolean registered = false;

        private FaceRegionPatchS2C(RegistryFriendlyByteBuf buf) {
            this(FaceRegionPatch.read(buf));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            patch.write(buf);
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

    public record PlayerPaintStrokeS2C(int entityId, String surface, Direction face, int x, int y,
                                       int color, int radius, boolean clearFace) implements CustomPacketPayload {
        public static final Type<PlayerPaintStrokeS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "player_paint_stroke_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PlayerPaintStrokeS2C> CODEC = StreamCodec.ofMember(PlayerPaintStrokeS2C::write, PlayerPaintStrokeS2C::new);
        private static boolean registered = false;

        public PlayerPaintStrokeS2C {
            surface = surface == null ? "" : surface;
            radius = Mth.clamp(radius, 1, 8);
        }

        private PlayerPaintStrokeS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readUtf(64), Direction.from3DDataValue(buf.readVarInt()),
                    buf.readVarInt(), buf.readVarInt(), buf.readInt(), buf.readVarInt(), buf.readBoolean());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(entityId);
            buf.writeUtf(surface);
            buf.writeVarInt(face.get3DDataValue());
            buf.writeVarInt(x);
            buf.writeVarInt(y);
            buf.writeInt(color);
            buf.writeVarInt(radius);
            buf.writeBoolean(clearFace);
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

    public record PlayerPaintDataS2C(int entityId, List<PlayerPaintStrokeS2C> strokes) implements CustomPacketPayload {
        private static final int MAX_PLAYER_PAINT_STROKES = 2048;
        public static final Type<PlayerPaintDataS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "player_paint_data_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PlayerPaintDataS2C> CODEC = StreamCodec.ofMember(PlayerPaintDataS2C::write, PlayerPaintDataS2C::new);
        private static boolean registered = false;

        public PlayerPaintDataS2C {
            strokes = List.copyOf(strokes.size() > MAX_PLAYER_PAINT_STROKES
                    ? strokes.subList(strokes.size() - MAX_PLAYER_PAINT_STROKES, strokes.size())
                    : strokes);
        }

        private PlayerPaintDataS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt(), readPlayerPaintStrokes(buf));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(entityId);
            buf.writeVarInt(Math.min(strokes.size(), MAX_PLAYER_PAINT_STROKES));
            for (int i = 0; i < Math.min(strokes.size(), MAX_PLAYER_PAINT_STROKES); i++) {
                strokes.get(i).write(buf);
            }
        }

        private static List<PlayerPaintStrokeS2C> readPlayerPaintStrokes(RegistryFriendlyByteBuf buf) {
            int count = Math.min(buf.readVarInt(), MAX_PLAYER_PAINT_STROKES);
            List<PlayerPaintStrokeS2C> strokes = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                strokes.add(new PlayerPaintStrokeS2C(buf));
            }
            return strokes;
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

    public record ClearPlayerPaintS2C(int entityId) implements CustomPacketPayload {
        public static final Type<ClearPlayerPaintS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "clear_player_paint_sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ClearPlayerPaintS2C> CODEC = StreamCodec.ofMember(ClearPlayerPaintS2C::write, ClearPlayerPaintS2C::new);
        private static boolean registered = false;

        private ClearPlayerPaintS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(entityId);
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

    public record StoreBrushPresetC2S(int slot, int color) implements CustomPacketPayload {
        public static final Type<StoreBrushPresetC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_brush_preset_store"));
        public static final StreamCodec<RegistryFriendlyByteBuf, StoreBrushPresetC2S> CODEC = StreamCodec.ofMember(StoreBrushPresetC2S::write, StoreBrushPresetC2S::new);
        private static boolean registered = false;

        public StoreBrushPresetC2S {
            slot = 0;
        }

        private StoreBrushPresetC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(slot);
            buf.writeInt(color);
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

    public record RefillPaintBucketC2S(BlockPos pos) implements CustomPacketPayload {
        public static final Type<RefillPaintBucketC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "refill_paint_bucket"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RefillPaintBucketC2S> CODEC = StreamCodec.ofMember(RefillPaintBucketC2S::write, RefillPaintBucketC2S::new);
        private static boolean registered = false;

        public RefillPaintBucketC2S {
            pos = pos.immutable();
        }

        private RefillPaintBucketC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readBlockPos());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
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

    public record PaintStrokeC2S(BlockPos pos, Direction face, int x, int y, boolean clearFace, Vec3 hitPos) implements CustomPacketPayload {
        public static final Type<PaintStrokeC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_stroke"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PaintStrokeC2S> CODEC = StreamCodec.ofMember(PaintStrokeC2S::write, PaintStrokeC2S::new);
        private static boolean registered = false;

        public PaintStrokeC2S {
            pos = pos.immutable();
        }

        private PaintStrokeC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readBlockPos(), Direction.from3DDataValue(buf.readVarInt()), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(),
                    new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeVarInt(face.get3DDataValue());
            buf.writeVarInt(x);
            buf.writeVarInt(y);
            buf.writeBoolean(clearFace);
            buf.writeDouble(hitPos.x);
            buf.writeDouble(hitPos.y);
            buf.writeDouble(hitPos.z);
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

    public record PaperSizeC2S(int size) implements CustomPacketPayload {
        public static final Type<PaperSizeC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_paper_size"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PaperSizeC2S> CODEC = StreamCodec.ofMember(PaperSizeC2S::write, PaperSizeC2S::new);
        private static boolean registered = false;

        private PaperSizeC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(size);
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

    public record ImportPaintPaperC2S(String filename, byte[] imageBytes) implements CustomPacketPayload {
        private static final int MAX_IMAGE_BYTES = 8 * 1024 * 1024;
        public static final Type<ImportPaintPaperC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "import_paint_paper"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ImportPaintPaperC2S> CODEC = StreamCodec.ofMember(ImportPaintPaperC2S::write, ImportPaintPaperC2S::new);
        private static boolean registered = false;

        public ImportPaintPaperC2S {
            filename = filename == null ? "image.png" : filename;
            if (filename.length() > 128) {
                filename = filename.substring(0, 128);
            }
            imageBytes = imageBytes == null ? new byte[0] : imageBytes.clone();
            if (imageBytes.length > MAX_IMAGE_BYTES) {
                byte[] limited = new byte[MAX_IMAGE_BYTES];
                System.arraycopy(imageBytes, 0, limited, 0, MAX_IMAGE_BYTES);
                imageBytes = limited;
            }
        }

        private ImportPaintPaperC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readUtf(128), buf.readByteArray(MAX_IMAGE_BYTES));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUtf(filename);
            buf.writeByteArray(imageBytes);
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

    /** Confirms a two-stage imported-image paper placement. Coordinates are the image's top-left microcell. */
    public record PlaceImportedPaperC2S(BlockPos pos, Direction face, int microX, int microY) implements CustomPacketPayload {
        public static final Type<PlaceImportedPaperC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "place_imported_paint_paper"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PlaceImportedPaperC2S> CODEC = StreamCodec.ofMember(PlaceImportedPaperC2S::write, PlaceImportedPaperC2S::new);
        private static boolean registered = false;

        public PlaceImportedPaperC2S {
            pos = pos.immutable();
            face = face == null ? Direction.UP : face;
            microX = Mth.clamp(microX, 0, PaintOverlayStore.SIZE - 1);
            microY = Mth.clamp(microY, 0, PaintOverlayStore.SIZE - 1);
        }

        private PlaceImportedPaperC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readBlockPos(), Direction.from3DDataValue(buf.readVarInt()), buf.readVarInt(), buf.readVarInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeVarInt(face.get3DDataValue());
            buf.writeVarInt(microX);
            buf.writeVarInt(microY);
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

    public record FaceKeyData(BlockPos pos, Direction face) {
        public FaceKeyData {
            pos = pos.immutable();
            face = face == null ? Direction.UP : face;
        }

        private static FaceKeyData read(RegistryFriendlyByteBuf buf) {
            return new FaceKeyData(buf.readBlockPos(), Direction.from3DDataValue(buf.readVarInt()));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeVarInt(face.get3DDataValue());
        }
    }

    public record PlaceImportedPaperBeginC2S(UUID imageId, String name, int width, int height, int totalBytes,
                                             byte[] sha256, BlockPos pos, Direction face, int microX, int microY,
                                             int targetWidth, int targetHeight, int rotation) implements CustomPacketPayload {
        private static final int HASH_LENGTH = 32;
        public static final Type<PlaceImportedPaperBeginC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "place_imported_paper_begin"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PlaceImportedPaperBeginC2S> CODEC = StreamCodec.ofMember(PlaceImportedPaperBeginC2S::write, PlaceImportedPaperBeginC2S::new);
        private static boolean registered = false;

        public PlaceImportedPaperBeginC2S {
            name = name == null ? "image" : name.substring(0, Math.min(name.length(), 128));
            width = Math.max(0, width);
            height = Math.max(0, height);
            totalBytes = Mth.clamp(totalBytes, 0, MAX_IMPORTED_IMAGE_BYTES);
            sha256 = sha256 == null ? new byte[0] : Arrays.copyOf(sha256, Math.min(sha256.length, HASH_LENGTH));
            pos = pos.immutable();
            face = face == null ? Direction.UP : face;
            microX = Mth.clamp(microX, 0, PaintOverlayStore.SIZE - 1);
            microY = Mth.clamp(microY, 0, PaintOverlayStore.SIZE - 1);
            rotation = Math.floorMod(rotation, 4);
            int rotatedWidth = (rotation & 1) == 0 ? width : height;
            int rotatedHeight = (rotation & 1) == 0 ? height : width;
            targetWidth = Mth.clamp(targetWidth, 1, Math.max(1, rotatedWidth));
            targetHeight = Mth.clamp(targetHeight, 1, Math.max(1, rotatedHeight));
        }

        private PlaceImportedPaperBeginC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readUtf(128), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readByteArray(HASH_LENGTH), buf.readBlockPos(), Direction.from3DDataValue(buf.readVarInt()),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(imageId);
            buf.writeUtf(name);
            buf.writeVarInt(width);
            buf.writeVarInt(height);
            buf.writeVarInt(totalBytes);
            buf.writeByteArray(sha256);
            buf.writeBlockPos(pos);
            buf.writeVarInt(face.get3DDataValue());
            buf.writeVarInt(microX);
            buf.writeVarInt(microY);
            buf.writeVarInt(targetWidth);
            buf.writeVarInt(targetHeight);
            buf.writeVarInt(rotation);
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

    public record PlaceImportedPaperChunkC2S(UUID imageId, int sequence, byte[] bytes) implements CustomPacketPayload {
        public static final Type<PlaceImportedPaperChunkC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "place_imported_paper_chunk"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PlaceImportedPaperChunkC2S> CODEC = StreamCodec.ofMember(PlaceImportedPaperChunkC2S::write, PlaceImportedPaperChunkC2S::new);
        private static boolean registered = false;

        public PlaceImportedPaperChunkC2S {
            sequence = Math.max(0, sequence);
            bytes = bytes == null ? new byte[0] : Arrays.copyOf(bytes, Math.min(bytes.length, IMPORTED_IMAGE_CHUNK_BYTES));
        }

        private PlaceImportedPaperChunkC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readVarInt(), buf.readByteArray(IMPORTED_IMAGE_CHUNK_BYTES));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(imageId);
            buf.writeVarInt(sequence);
            buf.writeByteArray(bytes);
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

    public record PlaceImportedPaperCommitC2S(UUID imageId) implements CustomPacketPayload {
        public static final Type<PlaceImportedPaperCommitC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "place_imported_paper_commit"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PlaceImportedPaperCommitC2S> CODEC = StreamCodec.ofMember(PlaceImportedPaperCommitC2S::write, PlaceImportedPaperCommitC2S::new);
        private static boolean registered = false;

        private PlaceImportedPaperCommitC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(imageId);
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

    public record RequestImportedPaperImageC2S(UUID imageId) implements CustomPacketPayload {
        public static final Type<RequestImportedPaperImageC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "request_imported_paint_paper_image"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RequestImportedPaperImageC2S> CODEC = StreamCodec.ofMember(RequestImportedPaperImageC2S::write, RequestImportedPaperImageC2S::new);
        private static boolean registered = false;

        private RequestImportedPaperImageC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(imageId);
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

    public record ImportedPaperImageS2C(UUID imageId, int width, int height, byte[] pngBytes) implements CustomPacketPayload {
        private static final int MAX_IMAGE_BYTES = 8 * 1024 * 1024;
        public static final Type<ImportedPaperImageS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "imported_paint_paper_image"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ImportedPaperImageS2C> CODEC = StreamCodec.ofMember(ImportedPaperImageS2C::write, ImportedPaperImageS2C::new);
        private static boolean registered = false;

        public ImportedPaperImageS2C {
            width = Math.max(0, width);
            height = Math.max(0, height);
            pngBytes = pngBytes == null ? new byte[0] : Arrays.copyOf(pngBytes, Math.min(pngBytes.length, MAX_IMAGE_BYTES));
        }

        private ImportedPaperImageS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readVarInt(), buf.readVarInt(), buf.readByteArray(MAX_IMAGE_BYTES));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(imageId);
            buf.writeVarInt(width);
            buf.writeVarInt(height);
            buf.writeByteArray(pngBytes);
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

    /** Completes the asynchronous image-paper import request on the client. */
    public record ImportPaintPaperResultS2C(boolean success, String message, int width, int height) implements CustomPacketPayload {
        private static final int MAX_MESSAGE_LENGTH = 256;
        public static final Type<ImportPaintPaperResultS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "import_paint_paper_result"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ImportPaintPaperResultS2C> CODEC = StreamCodec.ofMember(ImportPaintPaperResultS2C::write, ImportPaintPaperResultS2C::new);
        private static boolean registered = false;

        public ImportPaintPaperResultS2C {
            message = message == null ? "" : message;
            if (message.length() > MAX_MESSAGE_LENGTH) {
                message = message.substring(0, MAX_MESSAGE_LENGTH);
            }
            width = Math.max(0, width);
            height = Math.max(0, height);
        }

        private ImportPaintPaperResultS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readBoolean(), buf.readUtf(MAX_MESSAGE_LENGTH), buf.readVarInt(), buf.readVarInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeBoolean(success);
            buf.writeUtf(message);
            buf.writeVarInt(width);
            buf.writeVarInt(height);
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

    public record PlaceImportedPaperResultS2C(UUID imageId, boolean success, String message) implements CustomPacketPayload {
        private static final int MAX_MESSAGE_LENGTH = 256;
        public static final Type<PlaceImportedPaperResultS2C> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "place_imported_paper_result"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PlaceImportedPaperResultS2C> CODEC = StreamCodec.ofMember(PlaceImportedPaperResultS2C::write, PlaceImportedPaperResultS2C::new);
        private static boolean registered = false;

        public PlaceImportedPaperResultS2C {
            message = message == null ? "" : message.substring(0, Math.min(message.length(), MAX_MESSAGE_LENGTH));
        }

        private PlaceImportedPaperResultS2C(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readBoolean(), buf.readUtf(MAX_MESSAGE_LENGTH));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(imageId);
            buf.writeBoolean(success);
            buf.writeUtf(message);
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

    public record EditorPaintStrokeC2S(BlockPos pos, Direction face, int x, int y, int tool, boolean clearFace, Vec3 hitPos) implements CustomPacketPayload {
        public static final Type<EditorPaintStrokeC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "editor_paint_stroke"));
        public static final StreamCodec<RegistryFriendlyByteBuf, EditorPaintStrokeC2S> CODEC = StreamCodec.ofMember(EditorPaintStrokeC2S::write, EditorPaintStrokeC2S::new);
        private static boolean registered = false;

        public EditorPaintStrokeC2S {
            pos = pos.immutable();
        }

        private EditorPaintStrokeC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readBlockPos(), Direction.from3DDataValue(buf.readVarInt()), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(),
                    new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeVarInt(face.get3DDataValue());
            buf.writeVarInt(x);
            buf.writeVarInt(y);
            buf.writeVarInt(tool);
            buf.writeBoolean(clearFace);
            buf.writeDouble(hitPos.x);
            buf.writeDouble(hitPos.y);
            buf.writeDouble(hitPos.z);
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

    public record EditorModelPaintStrokeC2S(int entityId, String surface, Direction face, int x, int y, int tool, boolean clearFace) implements CustomPacketPayload {
        public static final Type<EditorModelPaintStrokeC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "editor_model_paint_stroke"));
        public static final StreamCodec<RegistryFriendlyByteBuf, EditorModelPaintStrokeC2S> CODEC = StreamCodec.ofMember(EditorModelPaintStrokeC2S::write, EditorModelPaintStrokeC2S::new);
        private static boolean registered = false;

        public EditorModelPaintStrokeC2S {
            surface = surface == null ? "" : surface;
        }

        private EditorModelPaintStrokeC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readUtf(64), Direction.from3DDataValue(buf.readVarInt()), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(entityId);
            buf.writeUtf(surface);
            buf.writeVarInt(face.get3DDataValue());
            buf.writeVarInt(x);
            buf.writeVarInt(y);
            buf.writeVarInt(tool);
            buf.writeBoolean(clearFace);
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

    public record EditorPaperUseC2S(BlockPos pos, Direction face, boolean save) implements CustomPacketPayload {
        public static final Type<EditorPaperUseC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "editor_paper_use"));
        public static final StreamCodec<RegistryFriendlyByteBuf, EditorPaperUseC2S> CODEC = StreamCodec.ofMember(EditorPaperUseC2S::write, EditorPaperUseC2S::new);
        private static boolean registered = false;

        public EditorPaperUseC2S {
            pos = pos.immutable();
        }

        private EditorPaperUseC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readBlockPos(), Direction.from3DDataValue(buf.readVarInt()), buf.readBoolean());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeVarInt(face.get3DDataValue());
            buf.writeBoolean(save);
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

    public record RestoreFaceC2S(FaceData faceData) implements CustomPacketPayload {
        public static final Type<RestoreFaceC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "restore_paint_face"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RestoreFaceC2S> CODEC = StreamCodec.ofMember(RestoreFaceC2S::write, RestoreFaceC2S::new);
        private static boolean registered = false;

        private RestoreFaceC2S(RegistryFriendlyByteBuf buf) {
            this(FaceData.read(buf));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            faceData.write(buf);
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

    public record PaintRegionPatchC2S(FaceRegionPatch patch) implements CustomPacketPayload {
        public static final Type<PaintRegionPatchC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "paint_region_patch"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PaintRegionPatchC2S> CODEC = StreamCodec.ofMember(PaintRegionPatchC2S::write, PaintRegionPatchC2S::new);
        private static boolean registered = false;

        private PaintRegionPatchC2S(RegistryFriendlyByteBuf buf) {
            this(FaceRegionPatch.read(buf));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            patch.write(buf);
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

    public record RestoreModelFaceC2S(int entityId, String surface, Direction face, int[] pixels) implements CustomPacketPayload {
        public static final Type<RestoreModelFaceC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "restore_model_paint_face"));
        public static final StreamCodec<RegistryFriendlyByteBuf, RestoreModelFaceC2S> CODEC = StreamCodec.ofMember(RestoreModelFaceC2S::write, RestoreModelFaceC2S::new);
        private static final int MAX_MODEL_FACE_PIXELS = 4096;
        private static boolean registered = false;

        public RestoreModelFaceC2S {
            surface = surface == null ? "" : surface;
            pixels = pixels == null ? new int[0] : Arrays.copyOf(pixels, pixels.length);
            if (pixels.length > MAX_MODEL_FACE_PIXELS) {
                int[] clipped = new int[MAX_MODEL_FACE_PIXELS];
                System.arraycopy(pixels, 0, clipped, 0, clipped.length);
                pixels = clipped;
            }
        }

        private RestoreModelFaceC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readUtf(64), Direction.from3DDataValue(buf.readVarInt()), readModelPixels(buf));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(entityId);
            buf.writeUtf(surface);
            buf.writeVarInt(face.get3DDataValue());
            buf.writeVarInt(Math.min(pixels.length, MAX_MODEL_FACE_PIXELS));
            for (int i = 0; i < Math.min(pixels.length, MAX_MODEL_FACE_PIXELS); i++) {
                buf.writeInt(pixels[i]);
            }
        }

        private static int[] readModelPixels(RegistryFriendlyByteBuf buf) {
            int length = Math.max(0, buf.readVarInt());
            int[] pixels = new int[Math.min(length, MAX_MODEL_FACE_PIXELS)];
            for (int i = 0; i < length; i++) {
                int pixel = buf.readInt();
                if (i < pixels.length) {
                    pixels[i] = pixel;
                }
            }
            return pixels;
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

    public record ModelPaintStrokeC2S(int entityId, String surface, Direction face, int x, int y, boolean clearFace) implements CustomPacketPayload {
        public static final Type<ModelPaintStrokeC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "model_paint_stroke"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ModelPaintStrokeC2S> CODEC = StreamCodec.ofMember(ModelPaintStrokeC2S::write, ModelPaintStrokeC2S::new);
        private static boolean registered = false;

        public ModelPaintStrokeC2S {
            surface = surface == null ? "" : surface;
        }

        private ModelPaintStrokeC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readUtf(64), Direction.from3DDataValue(buf.readVarInt()), buf.readVarInt(), buf.readVarInt(), buf.readBoolean());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(entityId);
            buf.writeUtf(surface);
            buf.writeVarInt(face.get3DDataValue());
            buf.writeVarInt(x);
            buf.writeVarInt(y);
            buf.writeBoolean(clearFace);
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

    public record PlayerPaintStrokeC2S(int entityId, String surface, Direction face, int x, int y, boolean clearFace) implements CustomPacketPayload {
        public static final Type<PlayerPaintStrokeC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "player_paint_stroke"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PlayerPaintStrokeC2S> CODEC = StreamCodec.ofMember(PlayerPaintStrokeC2S::write, PlayerPaintStrokeC2S::new);
        private static boolean registered = false;

        public PlayerPaintStrokeC2S {
            surface = surface == null ? "" : surface;
        }

        private PlayerPaintStrokeC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readUtf(64), Direction.from3DDataValue(buf.readVarInt()),
                    buf.readVarInt(), buf.readVarInt(), buf.readBoolean());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(entityId);
            buf.writeUtf(surface);
            buf.writeVarInt(face.get3DDataValue());
            buf.writeVarInt(x);
            buf.writeVarInt(y);
            buf.writeBoolean(clearFace);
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

    public record ClearPlayerPaintC2S(int entityId) implements CustomPacketPayload {
        public static final Type<ClearPlayerPaintC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "clear_player_paint"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ClearPlayerPaintC2S> CODEC = StreamCodec.ofMember(ClearPlayerPaintC2S::write, ClearPlayerPaintC2S::new);
        private static boolean registered = false;

        private ClearPlayerPaintC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readVarInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(entityId);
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

    public record FillPaintBucketC2S(BlockPos pos, int color) implements CustomPacketPayload {
        public static final Type<FillPaintBucketC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "fill_paint_bucket"));
        public static final StreamCodec<RegistryFriendlyByteBuf, FillPaintBucketC2S> CODEC = StreamCodec.ofMember(FillPaintBucketC2S::write, FillPaintBucketC2S::new);
        private static boolean registered = false;

        public FillPaintBucketC2S {
            pos = pos.immutable();
            color &= 0xFFFFFF;
        }

        private FillPaintBucketC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readBlockPos(), buf.readInt());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeInt(color);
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

    public record LoadBrushFromBucketC2S(BlockPos pos) implements CustomPacketPayload {
        public static final Type<LoadBrushFromBucketC2S> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "load_brush_from_bucket"));
        public static final StreamCodec<RegistryFriendlyByteBuf, LoadBrushFromBucketC2S> CODEC = StreamCodec.ofMember(LoadBrushFromBucketC2S::write, LoadBrushFromBucketC2S::new);
        private static boolean registered = false;

        public LoadBrushFromBucketC2S {
            pos = pos.immutable();
        }

        private LoadBrushFromBucketC2S(RegistryFriendlyByteBuf buf) {
            this(buf.readBlockPos());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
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

    private static int[] sanitizePixels(int[] source) {
        int[] pixels = new int[PaintOverlayStore.FACE_PIXELS];
        System.arraycopy(source, 0, pixels, 0, Math.min(source.length, pixels.length));
        return pixels;
    }
}
