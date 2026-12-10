package com.kuilunfuzhe.monvhua.features.forensics.cards;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.minecraft.resources.ResourceLocation;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.kuilunfuzhe.monvhua.features.sidehotbar.SideHotbar;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

final class ClueCaseInventory {
    private ClueCaseInventory() {}

    private static final String JOURNAL = "$pending";
    private static final String MARKER_ID = "monvhua:clue_inventory_transaction";
    private static final net.fabricmc.fabric.api.attachment.v1.AttachmentType<String> MARKER =
        AttachmentRegistry.createPersistent(ResourceLocation.parse(MARKER_ID), Codec.STRING);
    private static final JsonPrimitive CLEAR_SLOT = new JsonPrimitive(false);

    static void initialize() {}

    static void collect(MinecraftServer server, ClueCardStore store, String id, boolean unbound) {
        String token = store.caseToken(id);
        JsonObject archive = read(server);
        var players = server.getPlayerList().getPlayers();
        recover(server, archive, players);
        var recorded = object(archive, token);
        var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        for (ServerPlayer player : players) {
            var inventory = player.getInventory();
            var side = SideHotbar.of(player);
            var previous = recorded.has(player.getUUID().toString())
                ? recorded.getAsJsonArray(player.getUUID().toString()) : null;
            var newItems = previous == null ? new JsonArray() : previous.deepCopy();
            var changes = new JsonObject();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (!belongs(stack, store, id, token, unbound)) continue;
                newItems.add(ItemStack.CODEC.encodeStart(ops, stack).getOrThrow(ClueCaseInventory::failure));
                changes.add("inventory_" + slot, CLEAR_SLOT);
            }
            for (int slot = 0; slot < side.getContainerSize(); slot++) {
                ItemStack stack = side.getItem(slot);
                if (!belongs(stack, store, id, token, unbound)) continue;
                newItems.add(ItemStack.CODEC.encodeStart(ops, stack).getOrThrow(ClueCaseInventory::failure));
                changes.add("side_" + slot, CLEAR_SLOT);
            }
            ItemStack carried = player.containerMenu.getCarried();
            if (belongs(carried, store, id, token, unbound)) {
                newItems.add(ItemStack.CODEC.encodeStart(ops, carried).getOrThrow(ClueCaseInventory::failure));
                changes.add("cursor", CLEAR_SLOT);
            }
            if (!changes.isEmpty()) stage(archive, player, token, newItems, changes);
        }
        commit(server, archive, players);
    }

    static void restore(MinecraftServer server, ClueCardStore store, String id, List<ServerPlayer> players) {
        JsonObject archive = read(server);
        recover(server, archive, players);
        String token = store.caseToken(id);
        if (!archive.has(token)) return;
        JsonObject recorded = archive.getAsJsonObject(token);
        var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        for (ServerPlayer player : players) {
            String key = player.getUUID().toString();
            if (!store.participant(id, player.getUUID()) || !recorded.has(key)) continue;
            Inventory inventory = player.getInventory();
            var slots = new ArrayList<ItemStack>();
            for (int i = 0; i < 36; i++) slots.add(inventory.getItem(i).copy());
            var pending = new JsonArray();
            for (var value : recorded.getAsJsonArray(key)) {
                ItemStack stack = ItemStack.CODEC.parse(ops, value).getOrThrow(ClueCaseInventory::failure);
                if ((stack.is(ClueCardItems.BLANK) || stack.is(ClueCardItems.BAG))
                        && ClueCardItems.data(stack, "clue_session").isEmpty()) {
                    var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
                    data.putString("clue_session", token);
                    stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
                }
                insert(slots, stack);
                if (!stack.isEmpty()) pending.add(ItemStack.CODEC.encodeStart(ops, stack).getOrThrow(ClueCaseInventory::failure));
            }
            var changes = new JsonObject();
            for (int i = 0; i < slots.size(); i++) {
                var stack = slots.get(i);
                if (!ItemStack.matches(inventory.getItem(i), stack)) {
                    changes.add("inventory_" + i, ItemStack.CODEC.encodeStart(ops, stack).getOrThrow(ClueCaseInventory::failure));
                }
            }
            if (!changes.isEmpty()) stage(archive, player, token, pending, changes);
            if (!pending.isEmpty()) player.sendSystemMessage(net.minecraft.network.chat.Component.literal("背包空间不足，剩余案件物资继续保管。腾出空间后可重新开启案件领取。"));
        }
        commit(server, archive, players);
    }

    static void recover(MinecraftServer server, ServerPlayer player) {
        recover(server, read(server), List.of(player));
    }

    private static void stage(JsonObject archive, ServerPlayer player, String token, JsonArray items, JsonObject slots) {
        var transaction = new JsonObject();
        transaction.addProperty("id", UUID.randomUUID().toString());
        transaction.addProperty("case", token);
        transaction.add("items", items);
        transaction.add("slots", slots);
        object(archive, JOURNAL).add(player.getUUID().toString(), transaction);
    }

    private static void commit(MinecraftServer server, JsonObject archive, List<ServerPlayer> players) {
        if (!archive.has(JOURNAL) || archive.getAsJsonObject(JOURNAL).isEmpty()) return;
        write(server, archive);
        recover(server, archive, players);
    }

    /** The player save holds both the slot changes and their transaction ID. */
    private static void recover(MinecraftServer server, JsonObject archive, List<ServerPlayer> players) {
        if (!archive.has(JOURNAL)) return;
        var journal = archive.getAsJsonObject(JOURNAL);
        var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        var processed = new ArrayList<ServerPlayer>();
        for (ServerPlayer player : players) {
            String key = player.getUUID().toString();
            if (!journal.has(key)) continue;
            var transaction = journal.getAsJsonObject(key);
            String id = transaction.get("id").getAsString();
            if (!id.equals(player.getAttached(MARKER))) {
                for (var change : transaction.getAsJsonObject("slots").entrySet()) {
                    String slot = change.getKey();
                    var stack = CLEAR_SLOT.equals(change.getValue()) ? ItemStack.EMPTY
                        : ItemStack.CODEC.parse(ops, change.getValue()).getOrThrow(ClueCaseInventory::failure);
                    if (slot.equals("cursor")) player.containerMenu.setCarried(stack);
                    else if (slot.startsWith("side_")) SideHotbar.of(player).setItem(Integer.parseInt(slot.substring(5)), stack);
                    else player.getInventory().setItem(Integer.parseInt(slot.substring(10)), stack);
                }
                player.setAttached(MARKER, id);
            }
            String token = transaction.get("case").getAsString();
            var items = transaction.getAsJsonArray("items");
            var recorded = object(archive, token);
            if (items.isEmpty()) recorded.remove(key);
            else recorded.add(key, items);
            if (recorded.isEmpty()) archive.remove(token);
            processed.add(player);
        }
        if (processed.isEmpty()) return;
        synchronize(server);
        if (processed.stream().anyMatch(player -> server.isSingleplayerOwner(player.getGameProfile()))) {
            server.saveEverything(true, true, true);
        } else {
            server.getPlayerList().saveAll();
        }
        for (ServerPlayer player : processed) {
            confirmSaved(server, player, player.getAttachedOrThrow(MARKER));
            journal.remove(player.getUUID().toString());
        }
        if (journal.isEmpty()) archive.remove(JOURNAL);
        write(server, archive);
    }

    private static void confirmSaved(MinecraftServer server, ServerPlayer player, String id) {
        Path file = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(player.getUUID() + ".dat");
        try {
            var data = net.minecraft.nbt.NbtIo.readCompressed(file, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
            if (server.isSingleplayerOwner(player.getGameProfile())) {
                Path world = server.getWorldPath(LevelResource.ROOT).resolve("level.dat");
                var root = net.minecraft.nbt.NbtIo.readCompressed(world, net.minecraft.nbt.NbtAccounter.unlimitedHeap());
                data = root.getCompoundOrEmpty("Data").getCompound("Player").orElse(data);
            }
            if (id.equals(data.getCompoundOrEmpty(net.fabricmc.fabric.api.attachment.v1.AttachmentTarget.NBT_ATTACHMENT_KEY)
                    .getStringOr(MARKER_ID, ""))) return;
        } catch (IOException e) {
            throw failure(e.toString());
        }
        throw failure("未能确认玩家背包已保存，操作记录已保留");
    }

    static void rebind(MinecraftServer server, String token, String previous, String next) {
        if (previous.equals(next)) return;
        JsonObject archive = read(server);
        recover(server, archive, server.getPlayerList().getPlayers());
        if (archive.has(JOURNAL)) {
            var journal = archive.getAsJsonObject(JOURNAL);
            if (journal.has(previous) || journal.has(next)) {
                throw failure("原玩家或新玩家有待恢复的物资，请其上线后再接续");
            }
        }
        if (!archive.has(token)) return;
        var recorded = archive.getAsJsonObject(token);
        if (recorded.has(previous)) {
            var destination = items(recorded, UUID.fromString(next));
            destination.addAll(recorded.remove(previous).getAsJsonArray());
            write(server, archive);
        }
    }

    static void delete(MinecraftServer server, ClueCardStore store, String id) {
        String token = store.caseToken(id);
        collect(server, store, id, id.equals(store.session()) && store.caseOpen());
        JsonObject archive = read(server);
        if (archive.has(JOURNAL)) {
            var journal = archive.getAsJsonObject(JOURNAL);
            journal.entrySet().removeIf(entry -> token.equals(entry.getValue().getAsJsonObject().get("case").getAsString()));
            if (journal.isEmpty()) archive.remove(JOURNAL);
        }
        archive.remove(token);
        write(server, archive);
    }

    private static boolean belongs(ItemStack stack, ClueCardStore store, String id, String token, boolean unbound) {
        if (stack.is(ClueCardItems.BAG) || stack.is(ClueCardItems.BLANK)) {
            String tagged = ClueCardItems.data(stack, "clue_session");
            return token.equals(tagged) || (unbound && tagged.isEmpty());
        }
        if (!stack.is(ClueCardItems.CARD)) return false;
        String card = ClueCardItems.data(stack, "clue_id");
        return store.cardInCase(card, id) || (unbound && card.isEmpty());
    }

    static void insert(List<ItemStack> slots, ItemStack incoming) {
        for (ItemStack existing : slots) {
            if (incoming.isEmpty()) return;
            if (existing.isEmpty()) continue;
            if (!ItemStack.isSameItemSameComponents(existing, incoming)) continue;
            int count = Math.min(incoming.getCount(), Math.max(0, existing.getMaxStackSize() - existing.getCount()));
            existing.grow(count);
            incoming.shrink(count);
        }
        for (int slot = 0; slot < slots.size() && !incoming.isEmpty(); slot++) {
            if (slots.get(slot).isEmpty()) slots.set(slot, incoming.split(incoming.getMaxStackSize()));
        }
    }

    private static JsonObject object(JsonObject parent, String key) {
        if (!parent.has(key)) parent.add(key, new JsonObject());
        return parent.getAsJsonObject(key);
    }

    private static JsonArray items(JsonObject parent, UUID player) {
        String id = player.toString();
        if (!parent.has(id)) parent.add(id, new JsonArray());
        return parent.getAsJsonArray(id);
    }

    private static void synchronize(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.getInventory().setChanged();
            player.inventoryMenu.broadcastChanges();
            if (player.containerMenu != player.inventoryMenu) player.containerMenu.broadcastChanges();
        }
    }

    private static Path path(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("monvhua_clue_case_inventory.json");
    }

    private static JsonObject read(MinecraftServer server) {
        try (var reader = Files.newBufferedReader(path(server))) {
            var archive = JsonParser.parseReader(reader).getAsJsonObject();
            for (var entry : archive.entrySet()) {
                if (entry.getKey().equals(JOURNAL)) continue;
                for (var owner : entry.getValue().getAsJsonObject().entrySet()) {
                    UUID.fromString(owner.getKey());
                    owner.getValue().getAsJsonArray();
                }
            }
            return archive;
        } catch (NoSuchFileException ignored) {
            return new JsonObject();
        } catch (IOException | RuntimeException e) {
            throw failure(e.toString());
        }
    }

    private static void write(MinecraftServer server, JsonObject archive) {
        Path target = path(server);
        try {
            Files.createDirectories(target.getParent());
            Path temporary = Files.createTempFile(target.getParent(), "monvhua_clue_case_inventory_", ".tmp");
            try {
                Files.writeString(temporary, ClueCardPackets.JSON.toJson(archive));
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (IOException e) {
            throw failure(e.toString());
        }
    }

    private static IllegalArgumentException failure(String detail) {
        return new IllegalArgumentException("案件物资 JSON 无法处理：" + detail);
    }
}
