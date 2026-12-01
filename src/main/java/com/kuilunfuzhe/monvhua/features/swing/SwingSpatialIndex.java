package com.kuilunfuzhe.monvhua.features.swing;

import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/** Finds swings by their complete moving structure instead of the pivot entity's section. */
public final class SwingSpatialIndex {
    private static final WeakHashMap<Level, SwingSectionIndex<SwingEntity>> BY_WORLD = new WeakHashMap<>();

    private SwingSpatialIndex() {
    }

    public static synchronized void register(SwingEntity swing) {
        if (swing.isRemoved()) return;
        BY_WORLD.computeIfAbsent(swing.level(), ignored -> new SwingSectionIndex<>()).update(swing, swing.structureBounds());
    }

    public static synchronized void unregister(SwingEntity swing) {
        SwingSectionIndex<SwingEntity> swings = BY_WORLD.get(swing.level());
        if (swings == null) return;
        swings.remove(swing);
    }

    public static synchronized List<SwingEntity> find(Level world, AABB bounds) {
        SwingSectionIndex<SwingEntity> swings = BY_WORLD.get(world);
        if (swings == null) return List.of();
        ArrayList<SwingEntity> result = new ArrayList<>();
        for (SwingEntity swing : swings.query(bounds)) {
            if (swing.isRemoved()) { swings.remove(swing); continue; }
            if (swing.isPickable() && swing.structureBounds().intersects(bounds)) result.add(swing);
        }
        return result;
    }
}
