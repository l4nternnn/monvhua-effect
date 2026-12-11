package com.kuilunfuzhe.monvhua.features.magicrefill;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

final class RefillStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int MAX_FILE_BYTES = 4 * 1024 * 1024;
    static final int MAX_RULES = 128;
    static final int MAX_TAG = 128;
    static final int MAX_ITEM_ID = 256;
    private static final int MAX_TEMPLATE = 4096;

    record Entry(String tag, String item) {
        ResourceLocation itemId() {
            int components = item.indexOf('[');
            return parseItemId(components < 0 ? item : item.substring(0, components));
        }

        Entry edit(String tag, ResourceLocation itemId) {
            return new Entry(tag, itemId.equals(itemId()) ? item : itemId.toString());
        }
    }

    static boolean validTag(String tag) {
        return !tag.isEmpty() && tag.length() <= MAX_TAG
                && tag.codePoints().noneMatch(c -> Character.isWhitespace(c) || Character.isISOControl(c));
    }

    static ResourceLocation parseItemId(String id) {
        if (id.isEmpty() || id.length() > MAX_ITEM_ID) return null;
        var location = ResourceLocation.tryParse(id);
        return location != null && !location.getPath().isEmpty() && location.toString().length() <= MAX_ITEM_ID
                ? location : null;
    }

    static Optional<List<Entry>> read(Path file) throws IOException {
        try (var reader = Files.newBufferedReader(file)) {
            if (Files.size(file) > MAX_FILE_BYTES) {
                throw new IOException("Magic refill configuration is too large");
            }
            return Optional.of(read(reader));
        } catch (NoSuchFileException e) {
            return Optional.empty();
        }
    }

    static List<Entry> read(Reader reader) throws IOException {
        try {
            var array = JsonParser.parseReader(reader).getAsJsonArray();
            if (array.size() > MAX_RULES) throw new IOException("Too many magic refill rules");
            var entries = new ArrayList<Entry>();
            var tags = new HashSet<String>();
            for (var value : array) {
                var rule = value.getAsJsonObject();
                var tag = rule.getAsJsonPrimitive("tag");
                var item = rule.getAsJsonPrimitive("item");
                if (tag == null || !tag.isString() || item == null || !item.isString()) {
                    throw new IOException("A magic refill rule requires string tag and item fields");
                }
                var entry = new Entry(tag.getAsString(), item.getAsString());
                if (!validTag(entry.tag()) || entry.item().length() > MAX_TEMPLATE
                        || entry.itemId() == null || !tags.add(entry.tag())) {
                    throw new IOException("Invalid or duplicate magic refill rule");
                }
                entries.add(entry);
            }
            return List.copyOf(entries);
        } catch (JsonParseException | IllegalStateException | ClassCastException e) {
            throw new IOException("Invalid magic refill JSON", e);
        }
    }

    static void write(Path file, List<Entry> entries) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), "magic-refill-", ".tmp");
        try {
            try (var writer = Files.newBufferedWriter(temp)) {
                GSON.toJson(entries, writer);
            }
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
