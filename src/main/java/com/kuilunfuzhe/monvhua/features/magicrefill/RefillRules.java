package com.kuilunfuzhe.monvhua.features.magicrefill;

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
import java.util.List;

final class RefillRules {
    private static final Logger LOGGER = LoggerFactory.getLogger(RefillRules.class);
    private static final ResourceLocation RESOURCE = ResourceLocation.fromNamespaceAndPath("monvhua", "magic_replacements.json");
    private static final CompoundTag MARKER = new CompoundTag();

    static {
        MARKER.putByte("is_magic", (byte) 1);
    }

    record Rule(String tag, ItemStack template) {}

    static List<RefillStore.Entry> defaults(MinecraftServer server) throws IOException {
        var resource = server.getResourceManager().getResource(RESOURCE);
        if (resource.isEmpty()) {
            return List.of();
        }
        try (var reader = resource.orElseThrow().openAsReader()) {
            return RefillStore.read(reader);
        }
    }

    static List<Rule> compile(MinecraftServer server, List<RefillStore.Entry> entries) {
        var parser = new ItemParser(server.registryAccess());
        return entries.stream().map(entry -> new Rule(entry.tag(), template(parser, entry.item()))).toList();
    }

    static ItemStack template(ItemParser parser, String item) {
        try {
            var input = new StringReader(item);
            var parsed = parser.parse(input);
            if (input.canRead()) return ItemStack.EMPTY;
            var stack = new ItemInput(parsed.item(), parsed.components()).createItemStack(1, true);
            if (stack.isEmpty()) return ItemStack.EMPTY;
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putByte("is_magic", (byte) 1));
            return stack;
        } catch (CommandSyntaxException | IllegalArgumentException exception) {
            LOGGER.debug("Unavailable magic refill item template", exception);
            return ItemStack.EMPTY;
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
        return player.getInventory().clearOrCountMatchingItems(RefillRules::isMagic, 0,
                player.inventoryMenu.getCraftSlots());
    }

    static void clear(ServerPlayer player) {
        Container crafting = player.inventoryMenu.getCraftSlots();
        player.getInventory().clearOrCountMatchingItems(RefillRules::isMagic, -1, crafting);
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
