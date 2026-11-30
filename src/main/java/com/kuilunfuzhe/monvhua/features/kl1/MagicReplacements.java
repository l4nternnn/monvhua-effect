package com.kuilunfuzhe.monvhua.features.kl1;

import com.google.gson.JsonParser;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.command.argument.ItemStackArgument;
import net.minecraft.command.argument.ItemStringReader;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.ItemEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

final class MagicReplacements {
    private static final Logger LOGGER = LoggerFactory.getLogger(MagicReplacements.class);
    private static final Identifier RESOURCE = Identifier.of("monvhua", "magic_replacements.json");
    private static final NbtCompound MARKER = new NbtCompound();

    static {
        MARKER.putByte("is_magic", (byte) 1);
    }

    record Rule(String tag, ItemStack template) {}

    static List<Rule> load(MinecraftServer server) {
        var resource = server.getResourceManager().getResource(RESOURCE);
        if (resource.isEmpty()) {
            return List.of();
        }
        try (var reader = resource.orElseThrow().getReader()) {
            var parser = new ItemStringReader(server.getRegistryManager());
            List<Rule> rules = new ArrayList<>();
            for (var entry : JsonParser.parseReader(reader).getAsJsonArray()) {
                var rule = entry.getAsJsonObject();
                String tag = rule.get("tag").getAsString();
                String item = rule.get("item").getAsString();
                ItemStack template = ItemStack.EMPTY;
                try {
                    var input = new StringReader(item);
                    var parsed = parser.consume(input);
                    template = new ItemStackArgument(parsed.item(), parsed.components()).createStack(1, true);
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
                && stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).matches(MARKER);
    }

    static void discardDrop(ItemEntity item) {
        if (isMagic(item.getStack())) {
            item.discard();
        }
    }

    static int count(ServerPlayerEntity player) {
        return player.getInventory().remove(MagicReplacements::isMagic, 0,
                player.playerScreenHandler.getCraftingInput());
    }

    static void clear(ServerPlayerEntity player) {
        Inventory crafting = player.playerScreenHandler.getCraftingInput();
        player.getInventory().remove(MagicReplacements::isMagic, -1, crafting);
        player.currentScreenHandler.sendContentUpdates();
        player.playerScreenHandler.onContentChanged(player.getInventory());
    }

    static boolean grant(ServerPlayerEntity player, Rule rule) {
        if (rule == null || rule.template().isEmpty() || player.getInventory().getEmptySlot() < 0) {
            return false;
        }
        return player.getInventory().insertStack(rule.template().copy());
    }
}
