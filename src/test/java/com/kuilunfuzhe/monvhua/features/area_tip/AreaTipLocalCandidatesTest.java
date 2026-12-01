package com.kuilunfuzhe.monvhua.features.area_tip;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

import static org.junit.jupiter.api.Assertions.*;

class AreaTipLocalCandidatesTest {
    static AreaTipAreaStore.StoredArea bounds(UUID group, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        return new AreaTipAreaStore.StoredArea(UUID.randomUUID(), group, BlockPos.ZERO, 1, 0,
                1, 1, 1, -1, new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ));
    }

    @Test void localTreeMatchesFullQueryAcrossShapesAndOriginalPriority() {
        var store = new AreaTipAreaStore();
        Random random = new Random(28517);
        UUID group = UUID.randomUUID();
        for (int i = 0; i < 600; i++) {
            int x = random.nextInt(300) - 150, y = random.nextInt(200) - 100, z = random.nextInt(300) - 150;
            if (i % 3 == 0) store.add(bounds(group, x, y, z, x + 12, y + 8, z + 12));
            else store.add(new AreaTipAreaStore.StoredArea(UUID.randomUUID(), group, new BlockPos(x, y, z),
                    i % 3, i % 3, 8, 5, 8, -1));
        }
        AABB anchor = new AABB(0, 0, 0, 0.6, 1.8, 0.6);
        var local = store.nearby(anchor.inflate(64));
        for (int i = 0; i < 2000; i++) {
            double x = random.nextInt(120) - 60, y = random.nextInt(120) - 60, z = random.nextInt(120) - 60;
            AABB box = new AABB(x, y, z, x + 0.6, y + 1.8, z + 0.6);
            assertEquals(store.firstContaining(box), store.firstContaining(box, local));
        }
        assertTrue(local.candidateCount() < store.toAreas().size());
        AABB outside = anchor.move(130, 0, 0);
        assertFalse(local.covers(outside));
        assertThrows(IllegalArgumentException.class, () -> store.firstContaining(outside, local));
    }

    @Test void hugeAreaAndNearbyInternalBoundaryBothAffectScheduling() {
        var huge = bounds(UUID.randomUUID(), -29_000_000, -100_000, -29_000_000, 29_000_000, 100_000, 29_000_000);
        AABB player = new AABB(0, 0, 0, 0.6, 1.8, 0.6);
        var index = new AreaTipSpatialIndex(List.of(huge));
        var local = index.nearby(player.inflate(64));
        assertEquals(1, local.candidateCount());
        assertEquals(32.67, local.boundaryDistance(player, 32.67), 1e-9);
        var small = bounds(UUID.randomUUID(), 3, -5, -5, 4, 5, 5);
        local = new AreaTipSpatialIndex(List.of(huge, small)).nearby(player.inflate(64));
        assertEquals(2.4, local.boundaryDistance(player, 32.67), 1e-9);
        assertEquals(huge, local.first(player, a -> a.contains(player.getCenter())).orElseThrow());
        AABB overlap = player.move(3, 0, 0);
        assertEquals(0, local.boundaryDistance(overlap, 32.67));
    }

    @Test void cacheCoverageLimitsDistanceEvenWhenNoAreasAreCached() {
        var local = new AreaTipSpatialIndex(List.of()).nearby(new AABB(-10, -10, -10, 10, 10, 10));
        AABB player = new AABB(8.5, 0, 0, 9.5, 1.8, 0.6);
        assertEquals(0.5, local.boundaryDistance(player, 100));
        assertEquals(0, local.candidateCount());
        assertThrows(IllegalArgumentException.class, () -> local.boundaryDistance(player.move(2, 0, 0), 100));
    }

    @Test void irregularInteriorIsConservativeAndExplicitBlockEnvelopeIsIncluded() {
        var sphere = new AreaTipAreaStore.StoredArea(UUID.randomUUID(), UUID.randomUUID(), BlockPos.ZERO,
                0, 0, 20, 20, 20, -1);
        AABB player = new AABB(0, 0, 0, 0.6, 1.8, 0.6);
        var local = new AreaTipSpatialIndex(List.of(sphere)).nearby(player.inflate(64));
        assertEquals(0, local.boundaryDistance(player, 100));
        var store = new AreaTipAreaStore();
        var blocks = store.add(new AreaTipAreaStore.StoredArea(UUID.randomUUID(), UUID.randomUUID(), BlockPos.ZERO,
                1, 0, 1, 1, 1, -1, BlockPos.ZERO, BlockPos.ZERO, List.of(new BlockPos(-20, -10, -30))));
        AABB blockBox = new AABB(-19.9, -9.9, -29.9, -19.8, -9.8, -29.8);
        var cached = store.nearby(blockBox.inflate(1));
        assertEquals(blocks, store.firstContaining(blockBox, cached).orElseThrow());
        assertEquals(0, cached.boundaryDistance(blockBox, 100));
    }

    @Test void localCacheRetainsOnlyNearbyLeavesInLargeDenseLayout() {
        var areas = new ArrayList<AreaTipAreaStore.StoredArea>();
        for (int x = 0; x < 40; x++) for (int z = 0; z < 40; z++)
            areas.add(bounds(UUID.randomUUID(), x * 32, -10, z * 32, x * 32 + 1, 10, z * 32 + 1));
        AABB player = new AABB(640.1, 0, 640.1, 640.7, 1.8, 640.7);
        var local = new AreaTipSpatialIndex(areas).nearby(player.inflate(64));
        assertTrue(local.candidateCount() <= 25);
        assertTrue(local.first(player, a -> a.contains(player.getCenter())).isPresent());
        System.out.println("AreaTip local cache: " + local.candidateCount() + " / " + areas.size() + " leaves");
    }

    @Test void nearestBoundaryPruningMatchesBruteForceIncludingUncachedAreas() {
        Random random = new Random(4659);
        var areas = new ArrayList<AreaTipAreaStore.StoredArea>();
        for (int i = 0; i < 300; i++) {
            int x = random.nextInt(400) - 200, y = random.nextInt(400) - 200, z = random.nextInt(400) - 200;
            areas.add(bounds(UUID.randomUUID(), x, y, z, x + random.nextInt(60), y + random.nextInt(60), z + random.nextInt(60)));
        }
        var index = new AreaTipSpatialIndex(areas);
        AABB coverage = new AABB(-64, -64, -64, 64, 64, 64);
        var local = index.nearby(coverage);
        for (int i = 0; i < 1000; i++) {
            double x = random.nextDouble(-63, 62), y = random.nextDouble(-63, 61), z = random.nextDouble(-63, 62);
            AABB box = new AABB(x, y, z, x + 0.6, y + 1.8, z + 0.6);
            double expected = Math.min(32.67, Math.min(Math.min(box.minX + 64, 64 - box.maxX),
                    Math.min(Math.min(box.minY + 64, 64 - box.maxY), Math.min(box.minZ + 64, 64 - box.maxZ))));
            for (var area : areas) {
                var min = area.minBlock();
                var max = area.maxBlock();
                double maxX = max.getX() + 1.0, maxY = max.getY() + 1.0, maxZ = max.getZ() + 1.0;
                double distance;
                if (box.minX >= min.getX() && box.maxX <= maxX
                        && box.minY >= min.getY() && box.maxY <= maxY
                        && box.minZ >= min.getZ() && box.maxZ <= maxZ) {
                    distance = java.util.stream.DoubleStream.of(box.minX - min.getX(), maxX - box.maxX,
                            box.minY - min.getY(), maxY - box.maxY, box.minZ - min.getZ(), maxZ - box.maxZ).min().orElseThrow();
                } else {
                    double dx = Math.max(0, Math.max(min.getX() - box.maxX, box.minX - maxX));
                    double dy = Math.max(0, Math.max(min.getY() - box.maxY, box.minY - maxY));
                    double dz = Math.max(0, Math.max(min.getZ() - box.maxZ, box.minZ - maxZ));
                    distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                }
                expected = Math.min(expected, distance);
            }
            assertEquals(expected, local.boundaryDistance(box, 32.67), 1e-9);
        }
    }
}
