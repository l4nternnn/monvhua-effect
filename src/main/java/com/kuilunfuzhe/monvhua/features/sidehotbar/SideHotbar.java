package com.kuilunfuzhe.monvhua.features.sidehotbar;

import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;

public final class SideHotbar {
    public static final int SIZE = 2;
    public static final int MENU_X = -34;
    public static final int MENU_Y = 142;
    public static final int MENU_SPACING = 18;
    public static final int SPACING = 20;
    private static Set<ResourceLocation> allowedItems = Set.of();

    public interface Holder {
        SimpleContainer monvhua$sideHotbar();
        int monvhua$sideSelection();
        void monvhua$sideSelection(int slot);
    }

    private SideHotbar() {}

    public static SimpleContainer of(Player player) {
        return ((Holder) player).monvhua$sideHotbar();
    }

    public static int selected(Player player) {
        return isAvailable(player) && player.isAlive() ? ((Holder) player).monvhua$sideSelection() : -1;
    }

    public static void select(Player player, int slot) {
        var holder = (Holder) player;
        if (holder.monvhua$sideSelection() == slot) return;
        if (player.isUsingItem() && player.getUsedItemHand() == net.minecraft.world.InteractionHand.MAIN_HAND) {
            player.stopUsingItem();
        }
        holder.monvhua$sideSelection(slot);
    }

    public static boolean canPlace(Player player, ItemStack stack) {
        // Vanilla menu synchronization corrects client prediction against the server's rules.
        return stack.isEmpty() || player.level().isClientSide
            || allowedItems.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public static boolean isAvailable(Player player) {
        return !player.getAbilities().instabuild && !player.isSpectator();
    }

    public static Slot menuSlot(Player player, int index) {
        return new Slot(of(player), index, MENU_X + index * MENU_SPACING, MENU_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return isActive() && canPlace(player, stack);
            }

            @Override
            public boolean mayPickup(Player actor) {
                return isActive();
            }

            @Override
            public boolean isActive() {
                return isAvailable(player);
            }
        };
    }

    public static void initialize() {
        SideHotbarSelection.register();
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var player : server.getPlayerList().getPlayers()) {
                if (!isAvailable(player)) select(player, -1);
                if (player.containerMenu != player.inventoryMenu) player.inventoryMenu.broadcastChanges();
            }
        });
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            allowedItems = Set.of();
            reload();
        });
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
            if (success) reload();
        });
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, player, alive) -> {
            if (!alive && !oldPlayer.isSpectator()
                && !player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
            for (int i = 0; i < SIZE; i++) {
                of(player).setItem(i, of(oldPlayer).getItem(i).copy());
            }
        });
    }

    private static void reload() {
        var path = FabricLoader.getInstance().getConfigDir().resolve("monvhua/side_hotbar.json");
        try {
            if (Files.notExists(path)) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, "{\"allowed_items\": []}\n");
            }
            try (var reader = Files.newBufferedReader(path)) {
                var ids = new HashSet<ResourceLocation>();
                for (var entry : JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("allowed_items")) {
                    if (!entry.isJsonPrimitive() || !entry.getAsJsonPrimitive().isString()) {
                        throw new IllegalArgumentException("Expected an item ID string");
                    }
                    String name = entry.getAsString();
                    var id = ResourceLocation.tryParse(name);
                    if (id == null || !name.contains(":")) {
                        throw new IllegalArgumentException("Expected a namespaced item ID: " + name);
                    }
                    ids.add(id);
                }
                allowedItems = Set.copyOf(ids);
            }
        } catch (IOException | RuntimeException error) {
            LoggerFactory.getLogger(SideHotbar.class).warn("Unable to load side hotbar whitelist: {}", path, error);
        }
    }
}
