package com.kuilunfuzhe.monvhua.features.kl1;

import com.google.gson.JsonParser;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.item.ItemInput;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

final class MagicReplacements {
    private static final Logger LOGGER = LoggerFactory.getLogger(MagicReplacements.class);
    private static final ResourceLocation RESOURCE = ResourceLocation.fromNamespaceAndPath("monvhua", "magic_replacements.json");
    private static final CompoundTag MARKER = new CompoundTag();

    static {
        MARKER.putByte("is_magic", (byte) 1);
    }

    record Rule(String tag, ItemStack template) {}

    static List<Rule> load(MinecraftServer server) {
        var resource = server.getResourceManager().getResource(RESOURCE);
        if (resource.isEmpty()) {
            return List.of();
        }
        try (var reader = resource.orElseThrow().openAsReader()) {
            var parser = new ItemParser(server.registryAccess());
            List<Rule> rules = new ArrayList<>();
            for (var entry : JsonParser.parseReader(reader).getAsJsonArray()) {
                var rule = entry.getAsJsonObject();
                String tag = rule.get("tag").getAsString();
                String item = rule.get("item").getAsString();
                ItemStack template = ItemStack.EMPTY;
                try {
                    var input = new StringReader(item);
                    var parsed = parser.parse(input);
                    template = new ItemInput(parsed.item(), parsed.components()).createItemStack(1, true);
                    if (input.canRead() || !isMagic(template)) {
                        throw new IllegalArgumentException("Invalid magic item template: " + item);
                    }
                } catch (CommandSyntaxException exception) {
                    LOGGER.error("KL1 cannot load magic template {} from {}", tag, item, exception);
                }
                rules.add(new Rule(tag, template));
            }
            if (rules.size() != 21 || rules.stream().map(Rule::tag).distinct().count() != 21) {
                throw new IllegalArgumentException("Expected 21 distinct KL1 magic replacement rules");
            }
            long loaded = rules.stream().filter(rule -> !rule.template().isEmpty()).count();
            if (loaded != 21) {
                LOGGER.error("KL1 magic replacements are disabled because {}/21 item templates are registered", loaded);
                return List.of();
            }
            LOGGER.info("KL1 magic replacement loaded {} of {} templates",
                    loaded, rules.size());
            return List.copyOf(rules);
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("KL1 cannot read {}", RESOURCE, exception);
            return List.of();
        }
    }

    static boolean isMagic(ItemStack stack) {
        return !stack.isEmpty()
                && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).matchedBy(MARKER);
    }

    static void discardDrop(ItemEntity item) {
        if (isMagic(item.getItem())) {
            item.discard();
        }
    }

    static int count(ServerPlayer player) {
        return player.getInventory().clearOrCountMatchingItems(MagicReplacements::isMagic, 0,
                player.inventoryMenu.getCraftSlots());
    }

    static void clear(ServerPlayer player) {
        Container crafting = player.inventoryMenu.getCraftSlots();
        player.getInventory().clearOrCountMatchingItems(MagicReplacements::isMagic, -1, crafting);
        player.containerMenu.broadcastChanges();
        player.inventoryMenu.slotsChanged(player.getInventory());
    }

    static boolean grant(ServerPlayer player, Rule rule) {
        if (rule == null || rule.template().isEmpty() || player.getInventory().getFreeSlot() < 0) {
            return false;
        }
        return player.getInventory().add(rule.template().copy());
    }
}
