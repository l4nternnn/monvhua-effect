package com.kuilunfuzhe.monvhua.features.forensics;

import com.kuilunfuzhe.monvhua.features.forensics.blood.*;
import com.kuilunfuzhe.monvhua.features.forensics.network.BloodTracePackets;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

public class BloodTransferRegressionTest {
    @Test public void legacyEventsStillClearSolesAndKeepOtherVictims() {
        var store=new BloodTransferStore();
        store.add("legacy-event","victim-a",4,100,0);
        store.transfer("legacy-event","shoe",2,8,1);
        store.add("shoe","victim-b",2,100,1);
        store.discard("legacy-event");
        assertEquals(2,store.available("shoe",2));
    }
    @Test public void washingThenDiscardingEventKeepsUnrelatedEventOnSole() {
        var store=new BloodTransferStore();
        store.add("a","victim",4,100,0,"a");
        store.add("b","victim",4,100,0,"b");
        store.transfer("a","shoe",2,8,1);
        store.transfer("b","shoe",2,8,1);
        store.clean("a",1,2,true);store.discard("a");
        assertEquals(2,store.available("shoe",2));
        assertEquals(2,store.available("b",2)); // Two units were already transferred to the sole.
        assertEquals(0,store.transfer("a","clean-shoe",2,8,2));
    }
    @Test public void batchLimitNeverMergesDifferentOrigins() {
        int previous=ForensicConfig.current.transfer.maxBatchesPerHolder;
        try {
            ForensicConfig.current.transfer.maxBatchesPerHolder=2;
            var store=new BloodTransferStore();
            assertTrue(store.add("shoe","a",2,100,0,"event-a"));
            assertTrue(store.add("shoe","b",2,100,0,"event-b"));
            assertTrue(store.add("shoe","a",1,100,0,"event-a"));
            assertFalse(store.add("shoe","c",1,100,0,"event-c"));
            store.discard("event-a");
            assertEquals(2,store.available("shoe",1));
            store.discard("event-b");
            assertEquals(0,store.available("shoe",1));
        } finally {ForensicConfig.current.transfer.maxBatchesPerHolder=previous;}
    }
    @Test public void discardingSourceEventAlsoRemovesCopiedSoleResidue() {
        var store = new BloodTransferStore();
        assertTrue(store.add("event-1", "corpse-1", 3, 100, 0, "event-1"));
        assertEquals(2, store.transfer("event-1", "shoe", 2, 4, 1));
        assertEquals(2, store.available("shoe", 1));
        store.discard("event-1");
        assertEquals(0, store.available("event-1", 1));
        assertEquals(0, store.available("shoe", 1));
        assertEquals(0, store.visible("shoe"));
    }
    @Test public void competingRecipientsCannotDuplicateBlood() {
        var store = new BloodTransferStore();
        assertTrue(store.add("pool", "victim", 4, 200, 0));
        assertEquals(3, store.transfer("pool", "shoe-a", 3, 4, 10));
        assertEquals(1, store.transfer("pool", "shoe-b", 3, 4, 10));
        assertEquals(0, store.available("pool", 10));
        assertEquals(4, store.available("shoe-a", 10) + store.available("shoe-b", 10));
        assertEquals(0, store.transfer("pool", "shoe-b", 3, 4, 10));
    }
    @Test public void transferDoesNotRefreshDryingAndDryEvidenceRemains() {
        var store = new BloodTransferStore(); store.add("source", "victim", 3, 100, 0);
        assertEquals(2, store.transfer("source", "hands", 2, 4, 99));
        assertEquals(0, store.available("hands", 100)); assertEquals(2, store.visible("hands"));
        assertEquals(0, store.transfer("hands", "third", 2, 4, 100));
    }
    @Test public void newWetBatchDoesNotReviveOldBlood() {
        var store = new BloodTransferStore(); store.add("pool", "a", 3, 100, 0); store.add("pool", "a", 2, 150, 50);
        assertEquals(2, store.available("pool", 110)); assertEquals(5, store.visible("pool"));
        assertEquals(2, store.transfer("pool", "shoes", 9, 4, 110)); assertEquals(0, store.available("shoes", 150));
    }
    @Test public void capacityAndSelfTransfersNeverConsumeSource() {
        var store = new BloodTransferStore(); store.add("a", "x", 5, 100, 0); store.add("b", "y", 4, 100, 0);
        assertEquals(0, store.transfer("a", "b", 2, 4, 10));
        assertEquals(0, store.transfer("a", "a", 2, 10, 10)); assertEquals(5, store.available("a", 10));
    }
    @Test public void finiteFootprintConsumptionAndMixturesSurviveReload() {
        var store = new BloodTransferStore(); store.add("shoe", "a", 2, 100, 0); store.add("shoe", "b", 2, 100, 0);
        assertEquals("mixed", store.sourceSummary("shoe", 1)); assertEquals(1, store.consume("shoe", 1, 1));
        var restored = BloodTransferStore.CODEC.parse(NbtOps.INSTANCE, BloodTransferStore.CODEC.encodeStart(NbtOps.INSTANCE, store).getOrThrow()).getOrThrow();
        assertEquals(3, restored.available("shoe", 2)); assertEquals(3, restored.consume("shoe", 100, 2));
        assertEquals(0, restored.consume("shoe", 1, 2)); assertTrue(restored.visible("shoe") > 0);
    }
    @Test public void boundedBatchesCannotExtendExpiry() {
        var store = new BloodTransferStore();
        for (int i = 0; i < 20; i++) store.add("pool", "same", 1, 100 + i, 0);
        assertTrue(store.record("pool").getListOrEmpty("batches").size() <= 8);
        assertEquals(20, store.available("pool", 0)); assertEquals(0, store.available("pool", 120));
    }
    @Test public void footprintGeometryHasToeHeelAndRotation() {
        var p = new BloodPatch("foot", BlockPos.ZERO, Direction.UP, .5f, .5f, .2f, 3, 32768L, 1);
        assertFalse(p.covers(.5, .5)); assertTrue(p.covers(.6, .5)); assertTrue(p.covers(.4, .5));
        assertFalse(p.covers(.5, .65)); assertEquals(p, BloodPatch.read(p.write()));
    }
    @Test public void newGeometryRoundTripsWithoutPrivateSource() {
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        var p = new BloodPatch(UUID.randomUUID().toString(), BlockPos.ZERO, Direction.UP, .5f, .5f, .16f, 3, 12345, 1);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            var packet = new BloodTracePackets.Sync("minecraft:overworld", 1, true, List.of(p), List.of());
            BloodTracePackets.Sync.CODEC.encode(buffer, packet); assertEquals(packet, BloodTracePackets.Sync.CODEC.decode(buffer));
        } finally { buffer.release(); }
    }
    @Test public void legacyTracesRemainReadableWithoutInventingWetRecords() {
        var root = new CompoundTag(); root.putInt("version", 1); root.put("patches", new ListTag());
        assertEquals(0, BloodTraceStore.CODEC.parse(NbtOps.INSTANCE, root).getOrThrow().size());
        assertEquals(0, new BloodTransferStore().available("legacy-event", 0));
    }
    @Test public void configRejectsUnsafeTimingAndProcessingMixinApplies() {
        var c = new ForensicConfig.Transfer(); assertTrue(c.valid()); c.sampleTicks = 0; assertFalse(c.valid());
        c = new ForensicConfig.Transfer(); c.stepDistance = Double.NaN; assertFalse(c.valid());
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        assertTrue(Arrays.stream(net.minecraft.world.inventory.AbstractContainerMenu.class.getDeclaredMethods()).anyMatch(m -> m.getName().contains("protectEvidence")));
        assertTrue(Arrays.stream(net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity.class.getDeclaredMethods()).anyMatch(m -> m.getName().contains("preserveResidue")));
        assertTrue(Arrays.stream(net.minecraft.world.level.block.CrafterBlock.class.getDeclaredMethods()).anyMatch(m -> m.getName().contains("preserveResidue")));
    }
}
