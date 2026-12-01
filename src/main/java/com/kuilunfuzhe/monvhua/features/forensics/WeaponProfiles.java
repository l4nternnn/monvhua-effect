package com.kuilunfuzhe.monvhua.features.forensics;

import com.google.gson.*;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.slf4j.LoggerFactory;
import java.util.*;

/** Item capabilities are not attacks: only the selected mode supplies components. */
public final class WeaponProfiles implements SimpleSynchronousResourceReloadListener {
    public static final String KEY = "monvhua:forensics";
    public record Component(String kind, double weight) {}
    public record Mode(String delivery, List<Component> components, boolean externalBleeding, double bleedingFactor) {
        public Mode(String delivery, List<Component> components) {
            this(delivery, components, defaultBleeding(components) > 0, defaultBleeding(components));
        }
        private static double defaultBleeding(List<Component> components) {
            return components.stream().filter(c -> c.kind().equals("cut") || c.kind().equals("puncture"))
                    .mapToDouble(Component::weight).sum();
        }
    }
    public record Profile(String id, int priority, Set<String> items, String tag, String defaultMode,
                          Map<String, Mode> modes) {}
    public record Selection(String profile, String mode, Mode definition) {}
    private static Map<String, Profile> profiles = Map.of();
    private static final Set<String> REPORTED_CONFLICTS = new HashSet<>();
    private static final List<String> TAG_KINDS = List.of("cut", "puncture", "blunt", "burn", "other");
    private static final Set<String> KINDS = Set.of("cut", "puncture", "blunt", "burn", "other", "unknown");

    @Override public ResourceLocation getFabricId() { return ResourceLocation.fromNamespaceAndPath("monvhua", "forensic_profiles"); }
    @Override public void onResourceManagerReload(ResourceManager manager) {
        Map<String, Profile> next = new TreeMap<>();
        try {
            for (var entry : manager.listResources("forensic_weapon_profiles", p -> p.getPath().endsWith(".json")).entrySet()) {
                String path = entry.getKey().getPath();
                String id = entry.getKey().getNamespace() + ":" + path.substring("forensic_weapon_profiles/".length(), path.length() - 5);
                try (var reader = entry.getValue().openAsReader()) {
                    next.put(id, parse(id, JsonParser.parseReader(reader).getAsJsonObject()));
                }
            }
            profiles = Map.copyOf(next);
            REPORTED_CONFLICTS.clear();
        } catch (Exception exception) {
            LoggerFactory.getLogger("monvhua-forensics").error("Invalid forensic weapon profiles; keeping previous configuration", exception);
        }
    }

    public static Profile parse(String id, JsonObject json) {
        if (json.get("schema_version").getAsInt() != 1) throw new IllegalArgumentException("Unsupported profile version: " + id);
        JsonObject match = json.getAsJsonObject("match");
        if (match.has("items") == match.has("tag")) throw new IllegalArgumentException("Use items OR tag: " + id);
        Set<String> items = new HashSet<>();
        if (match.has("items")) for (var item : match.getAsJsonArray("items")) items.add(ResourceLocation.parse(item.getAsString()).toString());
        String tag = match.has("tag") ? ResourceLocation.parse(match.get("tag").getAsString()).toString() : "";
        Map<String, Mode> modes = new LinkedHashMap<>();
        for (var entry : json.getAsJsonObject("modes").entrySet()) {
            if (!entry.getKey().matches("[a-z0-9_]{1,32}")) throw new IllegalArgumentException("Invalid mode: " + id);
            JsonObject value = entry.getValue().getAsJsonObject();
            String delivery = value.get("delivery").getAsString();
            if (!Set.of("melee", "projectile").contains(delivery)) throw new IllegalArgumentException("Invalid delivery: " + id);
            List<Component> components = new ArrayList<>();
            double total = 0;
            for (var element : value.getAsJsonArray("components")) {
                JsonObject c = element.getAsJsonObject();
                String kind = c.get("kind").getAsString();
                double weight = c.get("weight").getAsDouble();
                if (!KINDS.contains(kind) || !Double.isFinite(weight) || weight <= 0) throw new IllegalArgumentException("Invalid component: " + id);
                total += weight;
                components.add(new Component(kind, weight));
            }
            if (components.size() > 8 || Math.abs(total - 1) > 0.00001) throw new IllegalArgumentException("Component weights must sum to 1: " + id);
            double factor = value.has("bleeding_factor") ? value.get("bleeding_factor").getAsDouble()
                    : value.has("external_bleeding") && value.get("external_bleeding").getAsBoolean() ? 1 : Mode.defaultBleeding(components);
            if (!Double.isFinite(factor) || factor < 0 || factor > 4) throw new IllegalArgumentException("Invalid bleeding factor: " + id);
            boolean bleeding = value.has("external_bleeding") ? value.get("external_bleeding").getAsBoolean() : factor > 0;
            modes.put(entry.getKey(), new Mode(delivery, List.copyOf(components), bleeding, factor));
        }
        String defaultMode = json.get("default_mode").getAsString();
        if (!modes.containsKey(defaultMode) || modes.size() > 16) throw new IllegalArgumentException("Invalid default/modes: " + id);
        return new Profile(id, json.has("priority") ? json.get("priority").getAsInt() : 0,
                Set.copyOf(items), tag, defaultMode, Collections.unmodifiableMap(modes));
    }

    public static CompoundTag metadata(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompoundOrEmpty(KEY);
    }

    public static Profile profile(ItemStack stack) {
        String explicit = metadata(stack).getStringOr("profile", "");
        if (!explicit.isEmpty()) return profiles.get(explicit);
        String item = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        Profile best = null;
        boolean ambiguous = false;
        for (Profile p : profiles.values()) {
            if (!p.items.contains(item) && (p.tag.isEmpty() || !stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(p.tag))))) continue;
            if (best == null || p.priority > best.priority) { best = p; ambiguous = false; }
            else if (p.priority == best.priority) ambiguous = true;
        }
        if (ambiguous && REPORTED_CONFLICTS.add(item)) LoggerFactory.getLogger("monvhua-forensics").warn("Ambiguous equal-priority weapon profiles for {}; classification will be unknown", item);
        return ambiguous ? null : best;
    }

    public static Selection select(ItemStack stack, String delivery) {
        Profile p = profile(stack);
        if (p != null) {
            String selected = metadata(stack).getStringOr("selected_mode", p.defaultMode);
            Mode mode = p.modes.get(selected);
            if (mode == null) { selected = p.defaultMode; mode = p.modes.get(selected); }
            return mode.delivery.equals(delivery) ? new Selection(p.id, selected, mode) : null;
        }
        // Explicit but invalid profiles must not silently become another weapon.
        if (!metadata(stack).getStringOr("profile", "").isEmpty()) return null;
        // An ambiguous profile match must not escape into the capability-tag fallback.
        if (matchesConfiguredProfile(stack)) return null;
        return selectTags(capabilities(stack), metadata(stack).getStringOr("selected_mode", ""), delivery);
    }

    private static List<String> capabilities(ItemStack stack) {
        return TAG_KINDS.stream().filter(kind -> stack.is(TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath("monvhua", "forensics/can_" + kind)))).toList();
    }

    /** Multiple capability tags describe alternatives, not simultaneous damage components. */
    public static Selection selectTags(Collection<String> capabilities, String selected, String delivery) {
        if (!delivery.equals("melee")) return null;
        List<String> kinds = TAG_KINDS.stream().filter(capabilities::contains).toList();
        if (kinds.isEmpty()) return null;
        String kind;
        if (kinds.size() == 1) kind = kinds.getFirst();
        else if (kinds.contains(selected)) kind = selected;
        else return null; // No selected mode: preserve unknown instead of inventing a composite wound.
        return new Selection("tag:" + kind, kinds.size() == 1 ? "default" : kind,
                new Mode(delivery, List.of(new Component(kind, 1))));
    }

    public static String nextTagMode(Collection<String> capabilities, String selected) {
        List<String> kinds = TAG_KINDS.stream().filter(capabilities::contains).toList();
        return kinds.isEmpty() ? "" : kinds.get((kinds.indexOf(selected) + 1) % kinds.size());
    }

    public static String cycle(ItemStack stack) {
        Profile p = profile(stack);
        if (p == null) {
            // Invalid explicit profiles and equal-priority conflicts must not escape through tags.
            if (!metadata(stack).getStringOr("profile", "").isEmpty() || matchesConfiguredProfile(stack))
                return "此物品的攻击配置无效或存在冲突";
            String next = nextTagMode(capabilities(stack), metadata(stack).getStringOr("selected_mode", ""));
            if (next.isEmpty()) return "此物品没有有效的攻击模式配置";
            setSelectedMode(stack, next);
            return "攻击模式：" + Forensics.kindLabel(next);
        }
        List<String> modes = p.modes.entrySet().stream().filter(e -> e.getValue().delivery.equals("melee")).map(Map.Entry::getKey).toList();
        if (modes.isEmpty()) return "此物品没有近战模式";
        String next = modes.get((modes.indexOf(metadata(stack).getStringOr("selected_mode", p.defaultMode)) + 1) % modes.size());
        setSelectedMode(stack, next);
        return "攻击模式：" + switch (next) { case "slash" -> "挥砍"; case "thrust" -> "刺击"; case "pommel" -> "柄击"; default -> next; };
    }
    private static boolean matchesConfiguredProfile(ItemStack stack) {
        String item = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return profiles.values().stream().anyMatch(p -> p.items.contains(item)
                || (!p.tag.isEmpty() && stack.is(TagKey.create(Registries.ITEM, ResourceLocation.parse(p.tag)))));
    }
    private static void setSelectedMode(ItemStack stack, String selected) {
        CompoundTag root = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        CompoundTag meta = metadata(stack);
        meta.putString("selected_mode", selected); root.put(KEY, meta);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
    }

}
