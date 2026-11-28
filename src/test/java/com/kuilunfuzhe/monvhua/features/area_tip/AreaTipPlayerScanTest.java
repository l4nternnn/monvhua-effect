package com.kuilunfuzhe.monvhua.features.area_tip;

import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static com.kuilunfuzhe.monvhua.features.area_tip.AreaTipLocalCandidatesTest.bounds;
import static org.junit.jupiter.api.Assertions.*;

class AreaTipPlayerScanTest {
    private static final UUID GROUP = UUID.randomUUID();

    private static class CountingStore extends AreaTipAreaStore {
        int windows, queries;
        @Override AreaTipSpatialIndex.LocalCandidates nearby(Box coverage) {
            windows++;
            return super.nearby(coverage);
        }
        @Override Optional<StoredArea> firstContaining(Box box, AreaTipSpatialIndex.LocalCandidates candidates) {
            queries++;
            return super.firstContaining(box, candidates);
        }
    }

    private static CountingStore hugeStore() {
        var store = new CountingStore();
        store.add(bounds(GROUP, -29_000_000, -100_000, -29_000_000, 29_000_000, 100_000, 29_000_000));
        return store;
    }

    private static Box box(Vec3d pos) {
        return new Box(pos.x, pos.y, pos.z, pos.x + 0.6, pos.y + 1.8, pos.z + 0.6);
    }

    private static AreaTipPlayerScan.Result sample(AreaTipPlayerScan scan, CountingStore store, long tick, Vec3d pos) {
        return scan.sample(store, pos, box(pos), tick);
    }

    @Test void stationaryPlayersReuseBothCandidatesAndPreviousMatch() {
        var store = hugeStore();
        var scan = new AreaTipPlayerScan(new Object());
        assertEquals(Optional.of(GROUP), sample(scan, store, 1, Vec3d.ZERO).triggeredGroup());
        for (int i = 1; i <= 10; i++) {
            var result = sample(scan, store, 1 + i * 40, Vec3d.ZERO);
            assertTrue(result.triggeredGroup().isEmpty());
            assertEquals(40, result.nextInterval());
        }
        assertEquals(1, store.windows);
        assertEquals(1, store.queries);
    }

    @Test void averageSpeedGateSuppressesQueriesAndResumesAtCurrentPosition() {
        var store = hugeStore();
        var scan = new AreaTipPlayerScan(new Object());
        sample(scan, store, 1, Vec3d.ZERO);
        assertTrue(sample(scan, store, 6, new Vec3d(5, 0, 0)).triggeredGroup().isEmpty());
        assertEquals(5, sample(scan, store, 11, new Vec3d(10, 0, 0)).nextInterval());
        assertEquals(1, store.queries);
        var resumed = sample(scan, store, 16, new Vec3d(10, 0, 0));
        assertEquals(Optional.of(GROUP), resumed.triggeredGroup());
        assertEquals(2, store.queries);
        assertEquals(1, store.windows);
    }

    @Test void exactThresholdIsAllowedButAboveThresholdAndDiagonalOrVerticalSpeedAreSuppressed() {
        double distance = AreaTipPlayerScan.MAX_BLOCKS_PER_TICK * 5;
        for (Vec3d displacement : new Vec3d[]{new Vec3d(distance, 0, 0), new Vec3d(Math.nextDown(distance), 0, 0),
                new Vec3d(Math.nextUp(distance), 0, 0), new Vec3d(3, 0, 3), new Vec3d(0, 5, 0)}) {
            var store = hugeStore();
            var scan = new AreaTipPlayerScan(new Object());
            sample(scan, store, 1, Vec3d.ZERO);
            sample(scan, store, 6, displacement);
            assertEquals(displacement.lengthSquared() <= distance * distance ? 2 : 1, store.queries);
        }
    }

    @Test void revisionsInvalidateStationaryMatchesAndRemovedAreasCanBeReentered() {
        var store = new CountingStore();
        store.add(bounds(GROUP, 0, -5, -5, 0, 5, 5));
        var scan = new AreaTipPlayerScan(new Object());
        Vec3d pos = new Vec3d(0.2, 0, 0);
        assertEquals(Optional.of(GROUP), sample(scan, store, 1, pos).triggeredGroup());
        long revision = store.revision();
        UUID nextGroup = UUID.randomUUID();
        store.addLatest(bounds(nextGroup, 0, -5, -5, 0, 5, 5));
        assertTrue(store.revision() > revision);
        assertEquals(Optional.of(nextGroup), sample(scan, store, 6, pos).triggeredGroup());
        assertEquals(2, store.windows);
        store.removeGroupsNotIn(Set.of(UUID.randomUUID()));
        assertTrue(sample(scan, store, 11, pos).triggeredGroup().isEmpty());
        store.add(bounds(GROUP, 0, -5, -5, 0, 5, 5));
        assertEquals(Optional.of(GROUP), sample(scan, store, 16, pos).triggeredGroup());
    }

    @Test void movingOutOfCoverageRefreshesCacheWithoutTreatingSlowMovementAsOverspeed() {
        var store = hugeStore();
        var scan = new AreaTipPlayerScan(new Object());
        sample(scan, store, 1, Vec3d.ZERO);
        for (int i = 1; i <= 9; i++) sample(scan, store, 1 + i * 40, new Vec3d(i * 8, 0, 0));
        assertEquals(2, store.windows);
        assertEquals(10, store.queries);
    }

    @Test void storeIdentityEntityIdentityAndPostureAreNotConfusedWithCachedPosition() {
        Object player = new Object();
        var scan = new AreaTipPlayerScan(player);
        var store = hugeStore();
        sample(scan, store, 1, Vec3d.ZERO);
        assertTrue(scan.belongsTo(player));
        assertFalse(scan.belongsTo(new Object()));
        var crouched = new Box(0, 0, 0, 0.6, 1.5, 0.6);
        assertTrue(scan.sample(store, Vec3d.ZERO, crouched, 6).triggeredGroup().isEmpty());
        assertEquals(2, store.queries);
        var newDimension = hugeStore();
        assertEquals(store.revision(), newDimension.revision());
        assertEquals(Optional.of(GROUP), sample(scan, newDimension, 11, new Vec3d(1000, 0, 0)).triggeredGroup());
        assertEquals(1, newDimension.windows);
        var respawn = new AreaTipPlayerScan(new Object());
        assertEquals(Optional.of(GROUP), sample(respawn, newDimension, 16, new Vec3d(-1000, 0, 0)).triggeredGroup());
    }

    @Test void adjacentGroupsAndLeaveReenterKeepOriginalDeduplicationRules() {
        var store = new CountingStore();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        store.add(bounds(a, 0, -5, -5, 0, 5, 5));
        store.add(bounds(b, 1, -5, -5, 1, 5, 5));
        var scan = new AreaTipPlayerScan(new Object());
        assertEquals(Optional.of(a), sample(scan, store, 1, new Vec3d(0.1, 0, 0)).triggeredGroup());
        assertTrue(sample(scan, store, 6, new Vec3d(0.2, 0, 0)).triggeredGroup().isEmpty());
        assertEquals(Optional.of(b), sample(scan, store, 11, new Vec3d(1.1, 0, 0)).triggeredGroup());
        assertTrue(sample(scan, store, 16, new Vec3d(2.1, 0, 0)).triggeredGroup().isEmpty());
        assertEquals(Optional.of(b), sample(scan, store, 21, new Vec3d(1.1, 0, 0)).triggeredGroup());
        scan.retainGroups(Set.of(a));
        assertEquals(Optional.of(b), sample(scan, store, 26, new Vec3d(1.1, 0, 0)).triggeredGroup());
    }

    @Test void internalSmallAreaForcesMinimumIntervalEvenWhileLargeAreaWinsPriority() {
        var store = hugeStore();
        store.add(bounds(UUID.randomUUID(), 3, -5, -5, 4, 5, 5));
        var scan = new AreaTipPlayerScan(new Object());
        var result = sample(scan, store, 1, Vec3d.ZERO);
        assertEquals(Optional.of(GROUP), result.triggeredGroup());
        assertEquals(5, result.nextInterval());
    }

    @Test void intermediateDistanceRoundsDownToKeepPlayerPhasesStaggered() {
        var store = new CountingStore();
        store.add(bounds(GROUP, -19, -1000, -1000, 1000, 1000, 1000));
        var result = sample(new AreaTipPlayerScan(new Object()), store, 1, Vec3d.ZERO);
        assertEquals(20, result.nextInterval());
    }

    @Test void schedulingSimulationReducesFarChecksAndKeepsDenseChecksAtFiveTicks() {
        for (boolean dense : new boolean[]{false, true}) {
            var store = hugeStore();
            if (dense) store.add(bounds(UUID.randomUUID(), 0, -5, -5, 1, 5, 5));
            var schedule = new AreaTipScanSchedule();
            UUID player = UUID.randomUUID();
            var scan = new AreaTipPlayerScan(new Object());
            schedule.schedule(player, 1);
            int samples = 0;
            for (int tick = 1; tick <= 400; tick++) {
                for (UUID due : schedule.takeDue(tick)) {
                    samples++;
                    var result = sample(scan, store, tick, new Vec3d(tick * (dense ? 0.001 : 0.05), 0, 0));
                    schedule.schedule(due, tick + result.nextInterval());
                }
            }
            assertEquals(dense ? 80 : 10, samples);
            assertEquals(samples, store.queries);
            assertEquals(1, store.windows);
            System.out.println("AreaTip 400-tick " + (dense ? "dense" : "far") + " simulation: " + samples
                    + " scheduled samples, " + store.queries + " local queries, " + store.windows + " cache build(s)");
        }
    }
}
