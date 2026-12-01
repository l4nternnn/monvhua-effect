package com.kuilunfuzhe.monvhua.renderer.commandpanel;

import com.google.gson.*;
import com.kuilunfuzhe.monvhua.util.ExternalTextures;
import org.slf4j.LoggerFactory;
import java.awt.Font;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** One validated snapshot of the configured panel and any resource pack overrides. */
final class PanelUiResources {
    private static final String FOLDER = "command_panel_ui_and_text";
    private static final String DIRECTORY = "textures/gui/" + FOLDER;
    static final String BASE = DIRECTORY + "/";
    record Region(String key, String kind, int x, int y, int width, int height, int size, String text) {}
    record Snapshot(int width, int height, int renderScale, List<Region> regions, JsonObject names,
                    JsonObject descriptions, Map<ResourceLocation, BufferedImage> images, Font font, Font nameFont, boolean guides) {}
    static ResourceLocation id(String file) { return ResourceLocation.fromNamespaceAndPath("monvhua", BASE + file); }
    static volatile Snapshot current = fallback();
    static volatile int generation;

    static void reload(ResourceManager manager) {
        try {
            JsonObject layout = json(manager, "layout.json");
            JsonArray canvas = layout.getAsJsonArray("canvas");
            int width = integer(canvas.get(0), "canvas.width", 64, 2048);
            int height = integer(canvas.get(1), "canvas.height", 64, 2048);
            int renderScale = integer(layout.has("render_scale") ? layout.get("render_scale") : new JsonPrimitive(1),
                    "render_scale", 1, 4);
            List<Region> regions = new ArrayList<>();
            for (var entry : layout.getAsJsonObject("regions").entrySet()) {
                String key = entry.getKey();
                JsonObject r = entry.getValue().getAsJsonObject();
                regions.add(new Region(key, string(r,"kind","text"),
                        integer(r.get("x"), key+".x", -4096,4096), integer(r.get("y"),key+".y",-4096,4096),
                        integer(r.get("width"),key+".width",1,4096), integer(r.get("height"),key+".height",1,4096),
                        integer(r.get("size"),key+".size",1,512), string(r,"text","")));
            }
            JsonObject names = json(manager,"charactor_name.json");
            for (var entry : names.entrySet()) {
                if (entry.getValue().isJsonPrimitive()) { entry.getValue().getAsString(); continue; }
                JsonObject style = entry.getValue().getAsJsonObject();
                String name = style.get("name").getAsString();
                for (String color : List.of("color","first_color"))
                    if (style.has(color) && !style.get(color).getAsString().matches("#[0-9a-fA-F]{6}"))
                        throw new IllegalArgumentException(entry.getKey()+"."+color+": expected #RRGGBB");
                if (style.has("char_scales")) for (var scale : style.getAsJsonObject("char_scales").entrySet()) {
                    int index = Integer.parseInt(scale.getKey());
                    double value = scale.getValue().getAsDouble();
                    if (index < 1 || index > name.codePointCount(0,name.length()) || !Double.isFinite(value) || value <= 0 || value > 16)
                        throw new IllegalArgumentException(entry.getKey()+".char_scales."+scale.getKey());
                }
            }
            JsonObject descriptions = json(manager,"text.json");
            for (var e : descriptions.entrySet()) e.getValue().getAsString();
            Map<ResourceLocation,BufferedImage> images = new HashMap<>();
            loadExternalImages(images);
            // Resource searches require a directory without a trailing slash.
            loadImages(manager, DIRECTORY, images);
            loadImages(manager, "textures/gui/sprites/hud/heart", images);
            Font font = new Font(string(layout,"font_family","Microsoft YaHei"), Font.PLAIN, 20);
            if (layout.has("font_resource")) {
                try (InputStream stream = manager.getResourceOrThrow(ResourceLocation.parse(layout.get("font_resource").getAsString())).open()) {
                    font = Font.createFont(Font.TRUETYPE_FONT, stream);
                }
            }
            Font nameFont = new Font(string(layout,"name_font_family","STZhongsong"), Font.PLAIN, 20);
            if (layout.has("font_resource")) nameFont = font;
            current = new Snapshot(width,height,renderScale,List.copyOf(regions),names,descriptions,Map.copyOf(images),font,nameFont,
                    layout.has("debug_guides") && layout.get("debug_guides").getAsBoolean());
            generation++;
            LoggerFactory.getLogger("monvhua-panel-ui").info("Panel UI resources loaded: {}x{} logical, scale {}, {} regions, {} images, {} Panel UI resources loaded", width, height, renderScale, regions.size(), images.size(),ExternalTextures.directory().resolve(FOLDER));
        } catch (Exception ex) {
            LoggerFactory.getLogger("monvhua-panel-ui").error("Panel UI resource reload rejected; retaining last valid layout", ex);
        }
    }

    private static void loadExternalImages(Map<ResourceLocation, BufferedImage> images) throws IOException {
        Path root = ExternalTextures.directory().resolve(FOLDER);
        if (!Files.isDirectory(root)) {
            return;
        }
        try (var files = Files.walk(root)) {
            var paths = files.filter(Files::isRegularFile).sorted().iterator();
            while (paths.hasNext()) {
                Path file = paths.next();
                String relative = root.relativize(file).toString().replace('\\', '/').toLowerCase(Locale.ROOT);
                ResourceLocation id = relative.endsWith(".png") ? ResourceLocation.tryBuild("monvhua", BASE + relative) : null;
                if (id == null) {
                    continue;
                }
                try (InputStream input = Files.newInputStream(file)) {
                    BufferedImage image = ImageIO.read(input);
                    if (image == null) {
                        throw new IOException("Unreadable image: " + file);
                    }
                    images.put(id, image);
                } catch (IOException exception) {
                    LoggerFactory.getLogger("monvhua-panel-ui").warn("Could not load external panel image {}", file, exception);
                }
            }
        }
    }

    private static void loadImages(ResourceManager manager, String directory, Map<ResourceLocation,BufferedImage> images) throws IOException {
        for (var entry : manager.listResources(directory, id -> id.getPath().endsWith(".png")).entrySet()) {
            try (InputStream input = entry.getValue().open()) {
                BufferedImage image = ImageIO.read(input);
                if (image == null) throw new IOException("Unreadable image: "+entry.getKey());
                images.put(entry.getKey(),image);
            }
        }
    }
    private static JsonObject json(ResourceManager manager, String file) throws IOException {
        var resource = manager.getResource(id(file));
        try (Reader reader = resource.isPresent()
                ? new InputStreamReader(resource.get().open(), StandardCharsets.UTF_8)
                : Files.newBufferedReader(ExternalTextures.directory().resolve(FOLDER).resolve(file), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (RuntimeException ex) { throw new IOException(file+": "+ex.getMessage(),ex); }
    }
    private static int integer(JsonElement e, String field, int min, int max) {
        double value = e.getAsDouble();
        if (!Double.isFinite(value) || value != Math.rint(value) || value < min || value > max)
            throw new IllegalArgumentException(field+": out of range");
        return (int)value;
    }
    static String string(JsonObject object, String key, String fallback) {
        return object.has(key) ? object.get(key).getAsString() : fallback;
    }
    private static Snapshot fallback() {
        return new Snapshot(1000,640,1,List.of(new Region("提示","text",60,60,880,200,28,"面板资源尚未加载")),
                new JsonObject(),new JsonObject(),Map.of(),new Font("Dialog",Font.PLAIN,20),new Font("Dialog",Font.PLAIN,20),false);
    }
}
