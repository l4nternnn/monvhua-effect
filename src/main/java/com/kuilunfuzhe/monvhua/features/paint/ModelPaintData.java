package com.kuilunfuzhe.monvhua.features.paint;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.util.Mth;

public final class ModelPaintData {
    public static final String MODEL_PAINT_KEY = "model_paint_faces";
    // Model skins keep their native 16x16 texture density; only world paint faces use microcells.
    public static final int SIZE = PaintOverlayStore.BASE_SIZE;
    public static final int FACE_PIXELS = SIZE * SIZE;

    private ModelPaintData() {
    }

    public static List<ModelFace> readFaces(CompoundTag root, boolean slim) {
        if (root == null) {
            return List.of();
        }
        ListTag list = root.getListOrEmpty(MODEL_PAINT_KEY);
        List<ModelFace> faces = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i).orElse(null);
            if (entry == null) {
                continue;
            }
            String surface = entry.getStringOr("surface", "");
            Direction face = Direction.from3DDataValue(entry.getIntOr("face", Direction.SOUTH.get3DDataValue()));
            FaceSize size = size(surface, face, slim);
            int[] pixels = sanitizePixels(entry.getIntArray("pixels").orElse(new int[0]), size.width(), size.height());
            if (!surface.isEmpty() && hasPixels(pixels)) {
                faces.add(new ModelFace(surface, face, size.width(), size.height(), pixels));
            }
        }
        return faces;
    }

    public static boolean paint(CompoundTag root, String surface, Direction face, int x, int y, int radius, int color, boolean clearFace, boolean slim) {
        return paintLimited(root, surface, face, x, y, radius, color, clearFace, slim, Integer.MAX_VALUE).changed();
    }

    public static int[] copyFacePixels(CompoundTag root, String surface, Direction face, boolean slim) {
        if (surface == null || surface.isEmpty()) {
            return new int[0];
        }
        FaceSize size = size(surface, face, slim);
        ListTag list = root == null ? new ListTag() : root.getListOrEmpty(MODEL_PAINT_KEY);
        int index = findFace(list, surface, face);
        if (index < 0) {
            return new int[size.pixelCount()];
        }
        return sanitizePixels(list.getCompound(index)
                .flatMap(entry -> entry.getIntArray("pixels"))
                .orElse(new int[0]), size.width(), size.height());
    }

    public static boolean setFacePixels(CompoundTag root, String surface, Direction face, int[] pixels, boolean slim) {
        if (root == null || surface == null || surface.isEmpty()) {
            return false;
        }
        FaceSize size = size(surface, face, slim);
        int[] sanitized = sanitizePixels(pixels == null ? new int[0] : pixels, size.width(), size.height());
        ListTag list = root.getListOrEmpty(MODEL_PAINT_KEY);
        int index = findFace(list, surface, face);
        if (!hasPixels(sanitized)) {
            if (index < 0) {
                return false;
            }
            list.remove(index);
            writeList(root, list);
            return true;
        }
        CompoundTag entry = createFace(surface, face, size, sanitized);
        if (index >= 0) {
            list.set(index, entry);
        } else {
            list.add(entry);
        }
        writeList(root, list);
        return true;
    }

    public static PaintResult paintLimited(CompoundTag root, String surface, Direction face, int x, int y,
                                           int radius, int color, boolean clearFace, boolean slim, int budget) {
        if (surface == null || surface.isEmpty()) {
            return PaintResult.NONE;
        }
        FaceSize size = size(surface, face, slim);
        ListTag list = root.getListOrEmpty(MODEL_PAINT_KEY);
        int index = findFace(list, surface, face);
        if (clearFace) {
            if (index < 0) {
                return PaintResult.NONE;
            }
            list.remove(index);
            writeList(root, list);
            return new PaintResult(true, 0);
        }
        if (budget <= 0) {
            return PaintResult.NONE;
        }

        int[] pixels = index >= 0
                ? sanitizePixels(list.getCompound(index).flatMap(entry -> entry.getIntArray("pixels")).orElse(new int[0]), size.width(), size.height())
                : new int[size.pixelCount()];
        int normalizedColor = color;
        radius = Mth.clamp(radius, PaintOverlayFeature.MIN_RADIUS, PaintOverlayFeature.MAX_MANUAL_RADIUS);
        int radiusSquared = radius * radius;
        boolean changed = false;
        int changedPixels = 0;
        for (int dy = -radius + 1; dy <= radius - 1; dy++) {
            for (int dx = -radius + 1; dx <= radius - 1; dx++) {
                if (changedPixels >= budget) {
                    break;
                }
                if (dx * dx + dy * dy > radiusSquared) {
                    continue;
                }
                int px = x + dx;
                int py = y + dy;
                if (px < 0 || px >= size.width() || py < 0 || py >= size.height()) {
                    continue;
                }
                int pixelIndex = py * size.width() + px;
                if (pixels[pixelIndex] != normalizedColor) {
                    pixels[pixelIndex] = normalizedColor;
                    changed = true;
                    changedPixels++;
                }
            }
        }
        if (!changed) {
            return PaintResult.NONE;
        }
        if (index >= 0) {
            list.set(index, createFace(surface, face, size, pixels));
        } else {
            list.add(createFace(surface, face, size, pixels));
        }
        writeList(root, list);
        return new PaintResult(true, changedPixels);
    }

    private static int findFace(ListTag list, String surface, Direction face) {
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i).orElse(null);
            if (entry == null) {
                continue;
            }
            if (surface.equals(entry.getStringOr("surface", "")) && entry.getIntOr("face", -1) == face.get3DDataValue()) {
                return i;
            }
        }
        return -1;
    }

    private static CompoundTag createFace(String surface, Direction face, FaceSize size, int[] pixels) {
        CompoundTag entry = new CompoundTag();
        entry.putString("surface", surface);
        entry.putInt("face", face.get3DDataValue());
        entry.putInt("width", size.width());
        entry.putInt("height", size.height());
        entry.putIntArray("pixels", sanitizePixels(pixels, size.width(), size.height()));
        return entry;
    }

    private static void writeList(CompoundTag root, ListTag list) {
        for (int i = list.size() - 1; i >= 0; i--) {
            CompoundTag entry = list.getCompound(i).orElse(null);
            if (entry == null || !hasPixels(entry.getIntArray("pixels").orElse(new int[0]))) {
                list.remove(i);
            }
        }
        if (list.isEmpty()) {
            root.remove(MODEL_PAINT_KEY);
        } else {
            root.put(MODEL_PAINT_KEY, list);
        }
    }

    private static int[] sanitizePixels(int[] source, int width, int height) {
        int[] pixels = new int[Math.max(1, width * height)];
        if (source.length == pixels.length) {
            System.arraycopy(source, 0, pixels, 0, pixels.length);
            return pixels;
        }
        if (source.length == FACE_PIXELS && (width != SIZE || height != SIZE)) {
            for (int y = 0; y < height; y++) {
                int sourceY = Mth.clamp((int) (y * (double) SIZE / height), 0, SIZE - 1);
                for (int x = 0; x < width; x++) {
                    int sourceX = Mth.clamp((int) (x * (double) SIZE / width), 0, SIZE - 1);
                    pixels[y * width + x] = source[sourceY * SIZE + sourceX];
                }
            }
            return pixels;
        }
        System.arraycopy(source, 0, pixels, 0, Math.min(source.length, pixels.length));
        return pixels;
    }

    private static boolean hasPixels(int[] pixels) {
        return Arrays.stream(pixels).anyMatch(pixel -> pixel != 0);
    }

    public static FaceSize size(String surface, Direction face, boolean slim) {
        String baseSurface = baseSurface(surface);
        Direction effectiveFace = outerSourceFace(surface, face);
        int width = switch (baseSurface) {
            case "head" -> 8;
            case "body_upper", "body_lower" -> 8;
            case "left_arm_upper", "left_arm_lower", "right_arm_upper", "right_arm_lower" -> slim ? 3 : 4;
            case "left_leg_upper", "left_leg_lower", "right_leg_upper", "right_leg_lower" -> 4;
            default -> SIZE;
        };
        int height = switch (baseSurface) {
            case "head" -> 8;
            case "body_upper", "body_lower",
                 "left_arm_upper", "left_arm_lower", "right_arm_upper", "right_arm_lower",
                 "left_leg_upper", "left_leg_lower", "right_leg_upper", "right_leg_lower" -> 6;
            default -> SIZE;
        };
        int depth = switch (baseSurface) {
            case "head" -> 8;
            case "body_upper", "body_lower",
                 "left_arm_upper", "left_arm_lower", "right_arm_upper", "right_arm_lower",
                 "left_leg_upper", "left_leg_lower", "right_leg_upper", "right_leg_lower" -> 4;
            default -> SIZE;
        };
        return switch (effectiveFace) {
            case UP, DOWN -> new FaceSize(width, depth);
            case EAST, WEST -> new FaceSize(depth, height);
            default -> new FaceSize(width, height);
        };
    }

    private static Direction outerSourceFace(String surface, Direction fallback) {
        if (surface == null) {
            return fallback;
        }
        int marker = surface.indexOf("_outer_");
        if (marker < 0) {
            return fallback;
        }
        Direction direction = parseDirection(surface.substring(marker + "_outer_".length()));
        return direction == null ? fallback : direction;
    }

    private static String baseSurface(String surface) {
        if (surface == null) {
            return null;
        }
        int outerIndex = surface.indexOf("_outer");
        return outerIndex >= 0 ? surface.substring(0, outerIndex) : surface;
    }

    private static Direction parseDirection(String name) {
        return switch (name) {
            case "down" -> Direction.DOWN;
            case "up" -> Direction.UP;
            case "north" -> Direction.NORTH;
            case "south" -> Direction.SOUTH;
            case "west" -> Direction.WEST;
            case "east" -> Direction.EAST;
            default -> null;
        };
    }

    public record FaceSize(int width, int height) {
        public FaceSize {
            width = Math.max(1, width);
            height = Math.max(1, height);
        }

        public int pixelCount() {
            return width * height;
        }
    }

    public record ModelFace(String surface, Direction face, int width, int height, int[] pixels) {
        public ModelFace {
            width = Math.max(1, width);
            height = Math.max(1, height);
            pixels = sanitizePixels(pixels, width, height);
        }
    }

    public record PaintResult(boolean changed, int changedPixels) {
        public static final PaintResult NONE = new PaintResult(false, 0);
    }
}
