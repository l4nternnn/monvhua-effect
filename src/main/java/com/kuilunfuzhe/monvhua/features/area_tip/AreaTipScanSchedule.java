package com.kuilunfuzhe.monvhua.features.area_tip;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/** Exactly one pending entry per player; polling touches only due buckets. Server thread only. */
final class AreaTipScanSchedule {
    private final TreeMap<Long, Set<UUID>> buckets = new TreeMap<>();
    private final Map<UUID, Long> dueByPlayer = new HashMap<>();

    void schedule(UUID player, long tick) {
        cancel(player);
        buckets.computeIfAbsent(tick, ignored -> new LinkedHashSet<>()).add(player);
        dueByPlayer.put(player, tick);
    }

    void cancel(UUID player) {
        Long tick = dueByPlayer.remove(player);
        if (tick == null) return;
        Set<UUID> bucket = buckets.get(tick);
        bucket.remove(player);
        if (bucket.isEmpty()) buckets.remove(tick);
    }

    List<UUID> takeDue(long tick) {
        if (buckets.isEmpty() || buckets.firstKey() > tick) return List.of();
        List<UUID> due = new ArrayList<>();
        while (!buckets.isEmpty() && buckets.firstKey() <= tick) {
            var bucket = buckets.pollFirstEntry();
            for (UUID player : bucket.getValue()) {
                dueByPlayer.remove(player);
                due.add(player);
            }
        }
        return due;
    }

    void clear() {
        buckets.clear();
        dueByPlayer.clear();
    }
}
