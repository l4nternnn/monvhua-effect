package com.kuilunfuzhe.monvhua.features.area_tip;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Updated only when scheduled, never once per player per game tick. Server thread only. */
final class AreaTipPlayerScan {
    static final int MIN_INTERVAL = 5;
    static final int MAX_INTERVAL = 40;
    static final double CACHE_MARGIN = 64.0D;
    // Nominal vanilla non-sprinting creative flight, independent of modified flight abilities.
    static final double MAX_BLOCKS_PER_TICK = 10.89D * 1.5D / 20.0D;
    private final Object playerIdentity;
    private AreaTipAreaStore storeIdentity;
    private AreaTipSpatialIndex.LocalCandidates candidates;
    private long cachedRevision;
    private Vec3 previousPosition;
    private long previousTick;
    private AABB checkedBox;
    private UUID currentGroup;
    private int interval = MIN_INTERVAL;

    AreaTipPlayerScan(Object playerIdentity) {
        this.playerIdentity = playerIdentity;
    }

    boolean belongsTo(Object player) {
        return playerIdentity == player;
    }

    Result sample(AreaTipAreaStore store, Vec3 position, AABB box, long tick) {
        if (storeIdentity != store || tick <= previousTick) {
            storeIdentity = store; // Each dimension owns a distinct store, even at revision zero.
            previousPosition = null;
            candidates = null;
            checkedBox = null;
            currentGroup = null;
        }
        Vec3 previous = previousPosition;
        long elapsed = tick - previousTick;
        previousPosition = position;
        previousTick = tick;
        if (previous != null) {
            double allowedDistance = MAX_BLOCKS_PER_TICK * elapsed;
            double distanceSquared = position.distanceToSqr(previous);
            // Interval-average displacement only, not instantaneous speed or actual path length.
            if (!Double.isFinite(distanceSquared) || distanceSquared > allowedDistance * allowedDistance) {
                checkedBox = null;
                currentGroup = null;
                return new Result(Optional.empty(), MIN_INTERVAL);
            }
        }
        boolean rebuild = candidates == null || cachedRevision != store.revision() || !candidates.covers(box);
        if (rebuild) {
            candidates = store.nearby(box.inflate(CACHE_MARGIN));
            cachedRevision = store.revision();
        } else if (box.equals(checkedBox)) {
            return new Result(Optional.empty(), interval);
        }
        UUID nextGroup = store.firstContaining(box, candidates).map(AreaTipAreaStore.StoredArea::groupId).orElse(null);
        checkedBox = box;
        UUID previousGroup = currentGroup;
        currentGroup = nextGroup;
        double distance = candidates.boundaryDistance(box, MAX_BLOCKS_PER_TICK * MAX_INTERVAL);
        // A workload heuristic, not a guarantee against crossing thin areas between samples.
        interval = Math.clamp((int) Math.floor(distance / MAX_BLOCKS_PER_TICK), MIN_INTERVAL, MAX_INTERVAL);
        // Round down to five-tick steps so players retain their staggered join phase.
        interval -= interval % MIN_INTERVAL;
        Optional<UUID> triggered = nextGroup != null && !nextGroup.equals(previousGroup)
                ? Optional.of(nextGroup) : Optional.empty();
        return new Result(triggered, interval);
    }

    void retainGroups(Set<UUID> validGroups) {
        if (currentGroup != null && !validGroups.contains(currentGroup)) {
            currentGroup = null;
            checkedBox = null;
        }
    }

    record Result(Optional<UUID> triggeredGroup, int nextInterval) {}
}
