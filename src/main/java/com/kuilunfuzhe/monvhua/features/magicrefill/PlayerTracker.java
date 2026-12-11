package com.kuilunfuzhe.monvhua.features.magicrefill;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.network.protocol.common.ServerboundCustomClickActionPacket;
import net.minecraft.server.level.ServerPlayer;

import com.kuilunfuzhe.monvhua.features.magicrefill.PhoneMessaging.Phone;

final class PlayerTracker {
    private static final Logger LOGGER = LoggerFactory.getLogger(PlayerTracker.class);
    private static final int PERIOD = 200;
    private static final int DIRTY_LIMIT = 32;
    private static final int FALLBACK_LIMIT = 8;

    private static final class Online {
        final ServerPlayer player;
        EnumSet<Phone> phones = EnumSet.noneOf(Phone.class);
        Phone sender;
        String lastAmbiguousTags = "";
        long fallbackDue;
        long lastCheckedTick = -1;

        Online(ServerPlayer player) {
            this.player = player;
        }
    }

    private List<RefillRules.Rule> rules = List.of();
    private boolean phoneEnabled;
    private final Map<UUID, Online> online = new HashMap<>();
    private final Map<Phone, Set<UUID>> holders = new EnumMap<>(Phone.class);
    private final Set<UUID> wardens = new HashSet<>();
    private final LinkedHashMap<UUID, Long> dirty = new LinkedHashMap<>();
    private final TreeMap<Long, LinkedHashSet<UUID>> fallback = new TreeMap<>();
    private final RefillMetrics metrics = new RefillMetrics();
    private long tick;
    private UUID checking;

    PlayerTracker() {
        for (var phone : Phone.values()) {
            holders.put(phone, new HashSet<>());
        }
    }

    void setRules(List<RefillRules.Rule> rules) {
        if (this.rules.isEmpty() && rules.isEmpty()) return;
        this.rules = rules;
        online.values().forEach(entry -> changed(entry.player));
    }

    boolean hasRules() {
        return !rules.isEmpty();
    }

    void setPhoneEnabled(boolean enabled) {
        phoneEnabled = enabled;
        if (!enabled) online.values().forEach(entry -> entry.sender = null);
    }

    boolean phoneEnabled() {
        return phoneEnabled;
    }

    void add(ServerPlayer player) {
        UUID id = player.getUUID();
        var entry = new Online(player);
        online.put(id, entry);
        scheduleFallback(id, entry, tick + 1 + Math.floorMod(id.hashCode(), PERIOD));
        refreshIndex(id, entry);
        changed(player);
    }

    void remove(UUID id) {
        var entry = online.remove(id);
        if (entry == null) {
            return;
        }
        dirty.remove(id);
        wardens.remove(id);
        for (var phone : entry.phones) {
            holders.get(phone).remove(id);
        }
        var bucket = fallback.get(entry.fallbackDue);
        bucket.remove(id);
        if (bucket.isEmpty()) {
            fallback.remove(entry.fallbackDue);
        }
    }

    void changed(ServerPlayer player) {
        UUID id = player.getUUID();
        var entry = online.get(id);
        if (entry != null && entry.player == player && !id.equals(checking)) {
            dirty.putIfAbsent(id, tick);
            metrics.queueDepth(dirty.size());
        }
    }

    void tagsChanged(ServerPlayer player) {
        var entry = online.get(player.getUUID());
        if (entry != null && entry.player == player) {
            updateWarden(player.getUUID(), player);
            changed(player);
        }
    }

    private boolean updateWarden(UUID id, ServerPlayer player) {
        return PhoneMessaging.isWardenRecipient(player) ? wardens.add(id) : wardens.remove(id);
    }

    private boolean refreshIndex(UUID id, Online entry) {
        boolean changed = updateWarden(id, entry.player);
        var phones = PhoneMessaging.heldPhones(entry.player);
        if (!phones.equals(entry.phones)) {
            for (var phone : entry.phones) {
                holders.get(phone).remove(id);
            }
            for (var phone : phones) {
                holders.get(phone).add(id);
            }
            entry.phones = phones;
            changed = true;
        }
        return changed;
    }

    private void scheduleFallback(UUID id, Online entry, long due) {
        entry.fallbackDue = due;
        fallback.computeIfAbsent(due, key -> new LinkedHashSet<>()).add(id);
    }

    void tick() {
        long start = System.nanoTime();
        tick++;
        for (int count = Math.min(DIRTY_LIMIT, dirty.size()); count > 0; count--) {
            var pending = dirty.pollFirstEntry();
            UUID id = pending.getKey();
            metrics.dirtyWait(tick - pending.getValue());
            reconcile(id, false, pending.getValue());
        }
        for (int count = 0; count < FALLBACK_LIMIT && !fallback.isEmpty()
                && fallback.firstKey() <= tick; count++) {
            var bucket = fallback.firstEntry();
            UUID id = bucket.getValue().removeFirst();
            if (bucket.getValue().isEmpty()) {
                fallback.pollFirstEntry();
            }
            scheduleFallback(id, online.get(id), Math.max(bucket.getKey() + PERIOD, tick + 1));
            metrics.fallbackWait(tick - bucket.getKey());
            if (!dirty.containsKey(id) && online.get(id).lastCheckedTick != tick) {
                reconcile(id, true, tick);
            }
        }
        metrics.tick(System.nanoTime() - start);
        if (tick % 18000 == 0) {
            report();
        }
    }

    private void reconcile(UUID id, boolean fromFallback, long queuedAt) {
        var entry = online.get(id);
        entry.lastCheckedTick = tick;
        var player = entry.player;
        boolean corrected = refreshIndex(id, entry);
        if (hasRules() && player.isAlive() && player.getTags().contains("player")) {
            checking = id;
            try {
                int count = RefillRules.count(player);
                if (count >= 2) {
                    RefillRules.clear(player);
                    dirty.putIfAbsent(id, tick);
                    metrics.queueDepth(dirty.size());
                    corrected = true;
                } else if (count == 0 && RefillRules.grant(player, chooseRule(entry))) {
                    metrics.grantWait(tick - queuedAt);
                    corrected = true;
                }
            } finally {
                checking = null;
            }
        }
        if (fromFallback && corrected) {
            metrics.fallbackCorrection();
        }
    }

    private RefillRules.Rule chooseRule(Online entry) {
        var tags = entry.player.getTags();
        RefillRules.Rule first = null;
        List<String> matches = new ArrayList<>();
        for (var rule : rules) {
            if (tags.contains(rule.tag())) {
                if (first == null) {
                    first = rule;
                }
                matches.add(rule.tag());
            }
        }
        String ambiguous = matches.size() > 1 ? String.join(", ", matches) : "";
        if (!ambiguous.isEmpty() && !ambiguous.equals(entry.lastAmbiguousTags)) {
            LOGGER.warn("Player {} has multiple magic refill tags: {}", entry.player.getUUID(), ambiguous);
        }
        entry.lastAmbiguousTags = ambiguous;
        return first;
    }

    void openPhone(ServerPlayer player) {
        var entry = online.get(player.getUUID());
        if (entry != null && entry.player == player) {
            entry.sender = PhoneMessaging.openPhone(player);
        }
    }

    private List<ServerPlayer> wardenRecipients() {
        return wardens.stream().map(online::get).map(entry -> entry.player)
                .filter(PhoneMessaging::isWardenRecipient).toList();
    }

    void dialog(ServerPlayer player, ServerboundCustomClickActionPacket packet, int receivedTick) {
        var entry = online.get(player.getUUID());
        if (entry == null || entry.player != player) {
            return;
        }
        long start = System.nanoTime();
        try {
            if (PhoneMessaging.close(packet.id())) {
                if (entry.sender != null) {
                    PhoneMessaging.putDownPhone(player);
                    entry.sender = null;
                }
                return;
            }
            var message = PhoneMessaging.read(packet);
            if (message == null) {
                return;
            }
            if (PhoneMessaging.warden(packet.id())) {
                var recipients = wardenRecipients();
                PhoneMessaging.sendToWarden(player, message.text(), recipients);
                if (!recipients.isEmpty()) {
                    metrics.deliveryDelay(player.getServer().getTickCount() - receivedTick);
                }
                entry.sender = null;
                return;
            }
            if (entry.sender == null || message.target() == null || message.target() == Phone.MASTER
                    || !PhoneMessaging.holds(player, entry.sender)) {
                return;
            }
            // A submit can arrive before the next end-of-tick inventory reconciliation.
            for (UUID id : dirty.keySet()) {
                refreshIndex(id, online.get(id));
            }
            var recipients = holders.get(message.target()).stream().map(online::get).map(holder -> holder.player)
                    .filter(holder -> PhoneMessaging.holds(holder, message.target())).toList();
            PhoneMessaging.sendPrivate(player, entry.sender, message, recipients, wardenRecipients());
            if (!recipients.isEmpty()) {
                metrics.deliveryDelay(player.getServer().getTickCount() - receivedTick);
            }
            entry.sender = null;
        } finally {
            metrics.dialog(System.nanoTime() - start);
        }
    }

    void report() {
        LOGGER.info("Magic refill and phone metrics {}", metrics.report(tick, online.size()));
    }
}
