package com.kuilunfuzhe.monvhua.features.forensics.physics;

import com.kuilunfuzhe.monvhua.features.physics_preview.PhysicsPoseDocument;
import org.junit.jupiter.api.Test;

import java.util.Map;
import net.minecraft.world.phys.Vec3;

import static org.junit.jupiter.api.Assertions.*;

class CorpseRollingHistoryTest {
    private static PhysicsPoseDocument pose(float x) {
        return new PhysicsPoseDocument("SETTLED", 0,
                Map.of("torso", new PhysicsPoseDocument.Pose(x, 0, 0, 0, 0, 0, 1)),
                0, "test", "standard_six_v1", 1);
    }

    @Test
    void stationaryHistoryKeepsExactWindowBoundaryAndLatestFrame() {
        var history = new CorpseRollingHistory();
        var still = pose(0);
        for (long tick = 0; tick <= 3600; tick += 3) history.record(tick, Vec3.ZERO, still);
        assertEquals(0, history.snapshot().getFirst().tick());
        assertEquals(3600, history.snapshot().getLast().tick());
        assertTrue(history.snapshot().size() <= 721);

        history.record(3603, Vec3.ZERO, still);
        assertNull(history.poseAt(0, Vec3.ZERO));
        assertSame(still, history.poseAt(3603, Vec3.ZERO));
        assertTrue(history.snapshot().size() <= 721);
        history.expire(7204);
        assertTrue(history.snapshot().isEmpty());
    }

    @Test
    void relocationKeepsOlderFramesAtTheirWorldPosition() {
        var history = new CorpseRollingHistory();
        var nextOrigin = new Vec3(80, 0, 0);
        history.record(0, Vec3.ZERO, pose(81.25f));
        history.record(6, nextOrigin, pose(1.25f));

        assertEquals(history.poseAt(0, nextOrigin).poses(), history.poseAt(6, nextOrigin).poses());
        assertEquals(81.25f, history.poseAt(6, Vec3.ZERO).poses().get("torso").x());
    }
}
