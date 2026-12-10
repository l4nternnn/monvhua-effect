package com.kuilunfuzhe.monvhua.features.evil_eyes;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WallEyeSurfaceTest {
    @Test
    void allSixFacesUseTheSameBoundsForRenderingAndInteraction() {
        BlockPos block = new BlockPos(28, 64, -21);
        for (Direction face : Direction.values()) {
            WallEyeSurface eye = new WallEyeSurface(block, face);
            Vec3 hit = Vec3.atCenterOf(block).add(eye.normal().scale(0.5));
            Vec3 tangent = face.getAxis() == Direction.Axis.X ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
            assertTrue(eye.matches(new BlockHitResult(hit, face, block, false)), face.name());
            assertTrue(eye.matches(new BlockHitResult(hit.add(tangent.scale(0.3)), face, block, false)));
            assertFalse(eye.matches(new BlockHitResult(hit.add(tangent.scale(0.4)), face, block, false)));
            assertFalse(eye.matches(new BlockHitResult(hit, face.getOpposite(), block, false)));
            assertFalse(eye.matches(BlockHitResult.miss(hit, face, block)));
            assertEquals(block.relative(face), BlockPos.containing(eye.camera()));
        }
    }
}
