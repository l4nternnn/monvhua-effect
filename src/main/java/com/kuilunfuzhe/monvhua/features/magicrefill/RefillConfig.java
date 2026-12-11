package com.kuilunfuzhe.monvhua.features.magicrefill;

import com.kuilunfuzhe.monvhua.features.magicrefill.RefillPackets.Request;
import com.kuilunfuzhe.monvhua.features.magicrefill.RefillPackets.Result;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.Util;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

final class RefillConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger(RefillConfig.class);

    private final MinecraftServer server;
    private final PlayerTracker tracker;
    private final Path path;
    private List<RefillStore.Entry> entries = List.of();
    private List<RefillPackets.Row> rows = List.of();
    private long revision;
    private boolean loading = true;
    private boolean saving;
    private boolean hasOverride;
    private boolean savedReadFailed;
    private boolean defaultsReadFailed;
    private boolean closed;

    RefillConfig(MinecraftServer server, PlayerTracker tracker) {
        this.server = server;
        this.tracker = tracker;
        this.path = server.getWorldPath(LevelResource.ROOT).resolve("data/monvhua_magic_refill.json");
    }

    void load() {
        CompletableFuture.supplyAsync(() -> {
            try {
                return RefillStore.read(path);
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        }, Util.ioPool()).whenComplete((saved, error) -> server.execute(() -> {
            if (closed) return;
            loading = false;
            if (error != null) {
                savedReadFailed = true;
                LOGGER.error("Cannot read the saved magic refill rules; the file was left untouched", error);
                return;
            }
            hasOverride = saved.isPresent();
            entries = saved.orElseGet(List::of);
            reload();
        }));
    }

    void reload() {
        if (loading || saving || savedReadFailed) return;
        try {
            install(hasOverride ? entries : RefillRules.defaults(server));
            defaultsReadFailed = false;
        } catch (IOException e) {
            defaultsReadFailed = true;
            LOGGER.error("Cannot read the default magic refill rules; retaining the last valid list", e);
        }
        if (tracker.hasRules()) MagicRefill.stopLegacyRefills(server);
        MagicRefill.cleanLoadedDrops(server, tracker);
    }

    void close() {
        closed = true;
    }

    void handle(ServerPlayer player, Request request) {
        if (!ServerPlayNetworking.canSend(player, RefillPackets.State.TYPE)) return;
        if (request.action() == RefillPackets.Action.READ) {
            reply(player, request, loading ? Result.LOADING : failed() ? Result.READ_FAILED : Result.LOADED);
            return;
        }
        if (!canEdit(player)) {
            reply(player, request, Result.DENIED);
            return;
        }
        if (loading || saving || failed()) {
            reply(player, request, failed() ? Result.READ_FAILED : Result.BUSY);
            return;
        }
        if (request.revision() != revision) {
            reply(player, request, Result.STALE);
            return;
        }

        int index = request.index();
        boolean deleting = request.action() == RefillPackets.Action.DELETE;
        if (index >= entries.size() || index < (deleting ? 0 : -1)) {
            reply(player, request, Result.STALE);
            return;
        }
        var candidate = new ArrayList<>(entries);
        if (deleting) {
            candidate.remove(index);
        } else {
            if (index == -1 && entries.size() == RefillStore.MAX_RULES) {
                reply(player, request, Result.LIMIT);
                return;
            }
            String tag = request.tag().strip();
            if (!RefillStore.validTag(tag)) {
                reply(player, request, Result.INVALID_TAG);
                return;
            }
            var itemId = RefillStore.parseItemId(request.itemId().strip());
            if (itemId == null) {
                reply(player, request, Result.INVALID_ITEM);
                return;
            }
            for (int i = 0; i < entries.size(); i++) {
                if (i != index && entries.get(i).tag().equals(tag)) {
                    reply(player, request, Result.DUPLICATE_TAG);
                    return;
                }
            }
            var entry = index == -1 ? new RefillStore.Entry(tag, itemId.toString()) : entries.get(index).edit(tag, itemId);
            if (RefillRules.compile(server, List.of(entry)).getFirst().template().isEmpty()) {
                reply(player, request, Result.INVALID_ITEM);
                return;
            }
            if (index == -1) candidate.add(entry);
            else candidate.set(index, entry);
        }
        save(player, request, List.copyOf(candidate), deleting ? Result.DELETED : Result.SAVED);
    }

    private void save(ServerPlayer player, Request request, List<RefillStore.Entry> candidate, Result result) {
        saving = true;
        CompletableFuture.runAsync(() -> {
            try {
                RefillStore.write(path, candidate);
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        }, Util.ioPool()).whenComplete((unused, error) -> server.execute(() -> {
            if (closed) return;
            saving = false;
            if (error == null) {
                hasOverride = true;
                boolean wasActive = tracker.hasRules();
                install(candidate);
                if (!wasActive && tracker.hasRules()) MagicRefill.stopLegacyRefills(server);
            } else {
                LOGGER.error("Cannot save the magic refill rules; retaining the last valid list", error);
            }
            if (server.getPlayerList().getPlayer(player.getUUID()) == player) {
                reply(player, request, error == null ? result : Result.SAVE_FAILED);
            }
        }));
    }

    private void install(List<RefillStore.Entry> rules) {
        var compiled = RefillRules.compile(server, rules);
        var snapshot = new ArrayList<RefillPackets.Row>(rules.size());
        for (int i = 0; i < rules.size(); i++) {
            var entry = rules.get(i);
            snapshot.add(new RefillPackets.Row(entry.tag(), entry.itemId().toString(), !compiled.get(i).template().isEmpty()));
        }
        entries = rules;
        rows = List.copyOf(snapshot);
        revision++;
        tracker.setRules(compiled.stream().filter(rule -> !rule.template().isEmpty()).toList());
    }

    private boolean failed() {
        return savedReadFailed || defaultsReadFailed;
    }

    private boolean canEdit(ServerPlayer player) {
        return player.hasPermissions(2)
                || (!server.isDedicatedServer() && server.isSingleplayerOwner(player.getGameProfile()));
    }

    private void reply(ServerPlayer player, Request request, Result result) {
        if (ServerPlayNetworking.canSend(player, RefillPackets.State.TYPE)) {
            ServerPlayNetworking.send(player, new RefillPackets.State(request.id(), revision,
                    canEdit(player) && !loading && !failed(), result, rows));
        }
    }
}
