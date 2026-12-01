package com.kuilunfuzhe.monvhua.features.activity;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.kuilunfuzhe.monvhua.MonvhuaMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class EmotionCatalog {
    private static final List<Entry> ENTRIES;
    private static final Map<Integer, Entry> BY_ID;

    static {
        List<Entry> entries = new ArrayList<>(loadEntries());
        entries.sort(java.util.Comparator.comparingInt(Entry::id));
        ENTRIES = List.copyOf(entries);
        Map<Integer, Entry> byId = new HashMap<>();
        for (Entry entry : entries) {
            byId.put(entry.id(), entry);
        }
        BY_ID = Collections.unmodifiableMap(byId);
    }

    private EmotionCatalog() {
    }

    public static List<Entry> entries() {
        return ENTRIES;
    }

    public static Entry byId(int id) {
        return BY_ID.get(id);
    }

    public static boolean isValidId(int id) {
        return id == 0 || BY_ID.containsKey(id);
    }

    private static List<Entry> loadEntries() {
        Path manifest = FabricLoader.getInstance().getConfigDir().resolve("monvhua/textures/emotion/manifest.json");
        try (BufferedReader reader = Files.newBufferedReader(manifest, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonArray array = root.getAsJsonArray("entries");
            if (array == null) {
                return List.of();
            }
            List<Entry> entries = new ArrayList<>();
            Map<Integer, Boolean> usedIds = new HashMap<>();
            for (JsonElement element : array) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject object = element.getAsJsonObject();
                int id = object.get("id").getAsInt();
                String typeName = object.get("type").getAsString().toUpperCase(Locale.ROOT);
                Type type = switch (typeName) {
                    case "GIF" -> Type.GIF;
                    case "PROCEDURAL" -> Type.PROCEDURAL;
                    case "BLOCK_DISPLAY" -> Type.BLOCK_DISPLAY;
                    default -> Type.IMAGE;
                };
                String file = getString(object, "file");
                String effect = type == Type.PROCEDURAL || type == Type.BLOCK_DISPLAY
                        ? getString(object, "effect") : "";
                boolean validResource = file.isBlank() || isSafeFile(file);
                if (id <= 0 || id > 255 || usedIds.putIfAbsent(id, Boolean.TRUE) != null
                        || (type == Type.PROCEDURAL ? !isSafeEffect(effect) || !validResource
                        : type == Type.BLOCK_DISPLAY ? !isSafeBlockDisplayEffect(effect) || !file.isBlank()
                        : !isSafeFile(file))) {
                    continue;
                }
                entries.add(new Entry(
                        id,
                        file,
                        type,
                        effect,
                        file.isBlank() ? null : ResourceLocation.fromNamespaceAndPath(MonvhuaMod.MOD_ID, "textures/emotion/" + file)
                ));
            }
            return entries;
        } catch (NoSuchFileException exception) {
            MonvhuaMod.LOGGER.warn("Missing external emotion manifest: {}", manifest);
            return List.of();
        } catch (Exception exception) {
            MonvhuaMod.LOGGER.error("Failed to load emotion manifest {}", manifest, exception);
            return List.of();
        }
    }

    private static boolean isSafeFile(String file) {
        return file != null
                && !file.isBlank()
                && !file.contains("..")
                && file.matches("[a-z0-9_.-]+");
    }

    private static String getString(JsonObject object, String key) {
        return object.has(key) && !object.get(key).isJsonNull() ? object.get(key).getAsString() : "";
    }

    private static boolean isSafeEffect(String effect) {
        return "sleep_z".equals(effect)
                || "confused_scribble".equals(effect)
                || "questions".equals(effect)
                || "magic_diary".equals(effect)
                || "eat_food".equals(effect);
    }

    private static boolean isSafeBlockDisplayEffect(String effect) {
        return "chest_open".equals(effect);
    }

    public static boolean isProcedural(Entry entry) {
        return entry != null && entry.type() == Type.PROCEDURAL;
    }

    public static long animationCycleMillis(Entry entry) {
        if (!isProcedural(entry)) {
            return 1_000L;
        }
        return switch (entry.effect()) {
            case "sleep_z" -> 5_200L;
            case "confused_scribble" -> 1_200L;
            case "questions" -> 1_800L;
            case "magic_diary" -> 3_200L;
            case "eat_food" -> 2_400L;
            default -> 1_000L;
        };
    }

    public enum Type {
        IMAGE,
        GIF,
        PROCEDURAL,
        BLOCK_DISPLAY
    }

    public record Entry(int id, String file, Type type, String effect, ResourceLocation resourceId) {
    }
}
