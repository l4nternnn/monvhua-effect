package com.kuilunfuzhe.monvhua.features.swing;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** Registers every covered 16-block section, including those far below the entity pivot. */
final class SwingSectionIndex<T> {
    private final Map<T, Set<Long>> membership = new WeakHashMap<>();
    private final Map<Long, Set<T>> sections = new HashMap<>();

    void update(T value, AABB bounds) {
        // Weak keys avoid retaining unloaded entities. Also discard vacated sections.
        sections.values().removeIf(Set::isEmpty);
        Set<Long> keys = keys(bounds);
        if (keys.equals(membership.get(value))) return;
        remove(value);
        membership.put(value, keys);
        for (long key : keys) sections.computeIfAbsent(key, ignored -> Collections.newSetFromMap(new WeakHashMap<>())).add(value);
    }

    void remove(T value) {
        Set<Long> old = membership.remove(value);
        if (old == null) return;
        for (long key : old) {
            Set<T> bucket = sections.get(key);
            if (bucket == null) continue;
            bucket.remove(value);
            if (bucket.isEmpty()) sections.remove(key);
        }
    }

    Set<T> query(AABB bounds) {
        Set<T> found = new HashSet<>();
        for (long key : keys(bounds)) {
            Set<T> bucket = sections.get(key);
            if (bucket != null) {
                found.addAll(bucket);
                if (bucket.isEmpty()) sections.remove(key);
            }
        }
        return found;
    }

    private static Set<Long> keys(AABB box) {
        Set<Long> keys = new HashSet<>();
        for (int x = Mth.floor(box.minX) >> 4; x <= Mth.floor(box.maxX) >> 4; x++)
            for (int y = Mth.floor(box.minY) >> 4; y <= Mth.floor(box.maxY) >> 4; y++)
                for (int z = Mth.floor(box.minZ) >> 4; z <= Mth.floor(box.maxZ) >> 4; z++)
                    keys.add(BlockPos.asLong(x, y, z));
        return keys;
    }
}
