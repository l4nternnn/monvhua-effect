package com.kuilunfuzhe.monvhua.event;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;

public final class tag_pitch {
    private static final Map<String, String> TAG_NAMES;
    private static final Map<String, Component> TAG_COLORED_NAMES;
    private static final Map<String, Component> NAME_COLORED_NAMES;
    private static final Pattern TAG_TOKEN_PATTERN;
    private static final Pattern COLORED_TOKEN_PATTERN;

    static {
        Map<String, String> names = new LinkedHashMap<>();
        names.put("ema", "樱羽艾玛");
        names.put("cero", "二阶堂希罗");
        names.put("nnk", "黑部奈叶香");
        names.put("mago", "宝生玛格");
        names.put("leiya", "莲见蕾雅");
        names.put("milya", "佐伯米利亚");
        names.put("sherry", "橘雪莉");
        names.put("yalisa", "紫藤亚里沙");
        names.put("noa", "城崎诺亚");
        names.put("anan", "夏目安安");
        names.put("yuki", "月代雪");
        names.put("mll", "冰上梅露露");
        names.put("coco", "泽渡可可");
        names.put("hanna", "远野汉娜");
        TAG_NAMES = Collections.unmodifiableMap(names);
        TAG_COLORED_NAMES = Collections.unmodifiableMap(createColoredNames(names));
        NAME_COLORED_NAMES = Collections.unmodifiableMap(createNameColoredNames(TAG_COLORED_NAMES));
        TAG_TOKEN_PATTERN = Pattern.compile("(?<![A-Za-z0-9_])@?(" + String.join("|", TAG_NAMES.keySet()) + ")(?![A-Za-z0-9_])", Pattern.CASE_INSENSITIVE);
        COLORED_TOKEN_PATTERN = Pattern.compile(
                "(?<![A-Za-z0-9_])@?(" + String.join("|", TAG_NAMES.keySet()) + ")(?![A-Za-z0-9_])"
                        + "|" + String.join("|", NAME_COLORED_NAMES.keySet().stream().map(Pattern::quote).toList()),
                Pattern.CASE_INSENSITIVE);
    }

    private tag_pitch() {
    }

    public static Map<String, String> mappings() {
        return TAG_NAMES;
    }

    public static boolean hasName(String tag) {
        String name = rawNameForTag(tag);
        return name != null && !name.isBlank();
    }

    public static String nameForTag(String tag) {
        String name = rawNameForTag(tag);
        return name == null || name.isBlank() ? tag : name;
    }

    public static int colorForTag(String tag, int fallback) {
        String key = keyForTag(tag);
        if (key == null) {
            return fallback;
        }
        return switch (key) {
            case "ema" -> 0xfc8eac;
            case "cero" -> 0x8b0000;
            case "nnk" -> 0x555555;
            case "mago" -> 0xaa00aa;
            case "leiya" -> 0xffaa00;
            case "milya" -> 0xffff55;
            case "sherry" -> 0x1e90ff;
            case "yalisa" -> 0xB1B7AC;
            case "noa" -> 0x55ffff;
            case "anan" -> 0x240090;
            case "yuki" -> 0xe0ffff;
            case "mll" -> 0xddb6ff;
            case "coco" -> 0xff6700;
            case "hanna" -> 0x5f9e3f;
            default -> fallback;
        };
    }

    public static String replaceTags(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        Matcher matcher = TAG_TOKEN_PATTERN.matcher(text);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String replacement = nameForTag(matcher.group(1));
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    public static Component coloredNameForTag(String tag) {
        String key = keyForTag(tag);
        Component text = key == null ? null : TAG_COLORED_NAMES.get(key);
        if (text != null) {
            return text.copy();
        }
        return Component.literal("◆ " + nameForTag(tag)).withStyle(ChatFormatting.LIGHT_PURPLE);
    }

    public static Component coloredNameForName(String name) {
        if (name == null || name.isBlank()) {
            return Component.literal("◆ 未知").withStyle(ChatFormatting.LIGHT_PURPLE);
        }
        String trimmed = name.trim();
        String key = keyForTag(trimmed);
        if (key != null) {
            return TAG_COLORED_NAMES.get(key).copy();
        }
        Component text = NAME_COLORED_NAMES.get(trimmed);
        if (text != null) {
            return text.copy();
        }
        Component replaced = coloredTextReplacingTags(name);
        if (replaced != null) {
            return replaced;
        }
        return Component.literal("◆ " + replaceTags(name)).withStyle(ChatFormatting.LIGHT_PURPLE);
    }

    public static String entityDisplayName(Entity entity) {
        return entityDisplayName(entity, "未知");
    }

    public static String entityDisplayName(Entity entity, String fallback) {
        if (entity == null) {
            return fallback;
        }
        for (String tag : entity.getTags()) {
            String name = rawNameForTag(tag);
            if (name != null && !name.isBlank()) {
                return name;
            }
        }
        return replaceTags(entity.getName().getString());
    }

    public static Component entityColoredName(Entity entity) {
        return entityColoredName(entity, "未知");
    }

    public static Component entityColoredName(Entity entity, String fallback) {
        if (entity == null) {
            return Component.literal("◆ " + fallback).withStyle(ChatFormatting.LIGHT_PURPLE);
        }
        for (String tag : entity.getTags()) {
            String key = keyForTag(tag);
            if (key != null) {
                return TAG_COLORED_NAMES.get(key).copy();
            }
        }
        return coloredNameForName(entity.getName().getString());
    }

    public static String tagForEntity(Entity entity) {
        if (entity == null) {
            return "";
        }
        for (String tag : entity.getTags()) {
            String key = keyForTag(tag);
            if (key != null) {
                return key;
            }
        }
        return "";
    }

    public static Component coloredNameForTagOrName(String tag, String name) {
        if (hasName(tag)) {
            return coloredNameForTag(tag);
        }
        return coloredNameForName(name);
    }

    private static String rawNameForTag(String tag) {
        String key = keyForTag(tag);
        return key == null ? null : TAG_NAMES.get(key);
    }

    private static String keyForTag(String tag) {
        if (tag == null) {
            return null;
        }
        String key = tag.trim().toLowerCase(Locale.ROOT);
        String name = TAG_NAMES.get(key);
        if (name != null) {
            return key;
        }
        int namespaceIndex = key.lastIndexOf(':');
        if (namespaceIndex >= 0 && namespaceIndex < key.length() - 1) {
            String unqualified = key.substring(namespaceIndex + 1);
            return TAG_NAMES.containsKey(unqualified) ? unqualified : null;
        }
        return null;
    }

    private static Map<String, Component> createColoredNames(Map<String, String> names) {
        Map<String, Component> colored = new LinkedHashMap<>();
        colored.put("ema", solid(names.get("ema"), 0xfc8eac));
        colored.put("cero", solid(names.get("cero"), 0x8b0000));
        colored.put("nnk", Component.literal("◆ ").withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.literal(names.get("nnk")).withStyle(ChatFormatting.DARK_GRAY)));
        colored.put("mago", Component.literal("◆ ").withStyle(ChatFormatting.DARK_PURPLE)
                .append(Component.literal(names.get("mago")).withStyle(ChatFormatting.DARK_PURPLE)));
        colored.put("leiya", Component.literal("◆ ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(names.get("leiya")).withStyle(ChatFormatting.GOLD)));
        colored.put("milya", Component.literal("◆ ").withStyle(ChatFormatting.YELLOW)
                .append(Component.literal(names.get("milya")).withStyle(ChatFormatting.YELLOW)));
        colored.put("sherry", solid(names.get("sherry"), 0x1e90ff));
        colored.put("yalisa", solid(names.get("yalisa"), 0xB1B7AC));
        colored.put("noa", Component.literal("◆ ").withStyle(ChatFormatting.AQUA)
                .append(Component.literal("城").withStyle(ChatFormatting.AQUA))
                .append(Component.literal("崎").withStyle(ChatFormatting.RED))
                .append(Component.literal("诺").withStyle(ChatFormatting.YELLOW))
                .append(Component.literal("亚").withStyle(ChatFormatting.LIGHT_PURPLE)));
        colored.put("anan", solid(names.get("anan"), 0x240090));
        colored.put("yuki", solid(names.get("yuki"), 0xe0ffff));
        colored.put("mll", solid(names.get("mll"), 0xddb6ff));
        colored.put("coco", solid(names.get("coco"), 0xff6700));
        colored.put("hanna", solid(names.get("hanna"), 0x5f9e3f));
        return colored;
    }

    private static Map<String, Component> createNameColoredNames(Map<String, Component> coloredByTag) {
        Map<String, Component> colored = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : TAG_NAMES.entrySet()) {
            Component text = coloredByTag.get(entry.getKey());
            if (text != null) {
                colored.put(entry.getValue(), text);
            }
        }
        colored.put("城崎诺亚", coloredByTag.get("noa"));
        colored.put("佐伯米莉亚", coloredByTag.get("milya"));
        colored.put("典狱长", Component.literal("◆ ").withStyle(ChatFormatting.WHITE)
                .append(Component.literal("典狱长").withStyle(ChatFormatting.WHITE)));
        return colored;
    }

    private static Component coloredTextReplacingTags(String text) {
        Matcher matcher = COLORED_TOKEN_PATTERN.matcher(text);
        MutableComponent result = Component.empty();
        int lastEnd = 0;
        boolean matched = false;
        while (matcher.find()) {
            if (matcher.start() > lastEnd) {
                result.append(Component.literal(text.substring(lastEnd, matcher.start())).withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            Component colored = coloredToken(matcher);
            if (colored != null) {
                result.append(colored.copy());
                matched = true;
            } else {
                result.append(Component.literal(matcher.group()).withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            lastEnd = matcher.end();
        }
        if (!matched) {
            return null;
        }
        if (lastEnd < text.length()) {
            result.append(Component.literal(text.substring(lastEnd)).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        return result;
    }

    private static Component coloredToken(MatchResult match) {
        String tag = match.group(1);
        if (tag != null) {
            String key = keyForTag(tag);
            return key == null ? null : TAG_COLORED_NAMES.get(key);
        }
        return NAME_COLORED_NAMES.get(match.group());
    }

    private static MutableComponent solid(String name, int color) {
        return Component.literal("◆ ").withColor(color).append(Component.literal(name).withColor(color));
    }
}
