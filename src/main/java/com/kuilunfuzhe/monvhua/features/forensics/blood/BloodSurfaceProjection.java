package com.kuilunfuzhe.monvhua.features.forensics.blood;

import com.kuilunfuzhe.monvhua.features.paint.PaintSurface;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.*;

public final class BloodSurfaceProjection {
    private BloodSurfaceProjection() {}
    public static boolean supported(ServerLevel world, BlockPos pos) {
        return world.hasChunkAt(pos) && world.getFluidState(pos).isEmpty()
                && Block.isShapeFullBlock(world.getBlockState(pos).getCollisionShape(world, pos));
    }
    public static BlockHitResult cast(ServerLevel world, Vec3 from, Vec3 to, Entity entity) {
        // Never let forensic raycasts load another chunk.
        for (int i = 0; i <= 16; i++) if (!world.hasChunkAt(BlockPos.containing(from.lerp(to, i / 16.0)))) return null;
        BlockHitResult hit = world.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, entity));
        return hit.getType() == HitResult.Type.BLOCK && supported(world, hit.getBlockPos()) ? hit : null;
    }
    public static BloodPatch impact(BlockHitResult hit, float radius, long seed) {
        BlockPos pos = hit.getBlockPos(); Direction face = hit.getDirection();
        Vec3 origin = PaintSurface.point(pos, face, 0, 0, 1, 0), offset = hit.getLocation().subtract(origin);
        float u = (float) offset.dot(PaintSurface.point(pos, face, 1, 0, 1, 0).subtract(origin));
        float v = (float) offset.dot(PaintSurface.point(pos, face, 0, 1, 1, 0).subtract(origin));
        return new BloodPatch(UUID.randomUUID().toString(), pos, face, u, v, radius, 0, seed, 1);
    }
    /** At most nine surface checks. Flood-fill prevents a disk crossing a gap. */
    public static Set<BlockPos> poolSupports(ServerLevel world, BlockPos center) {
        Set<BlockPos> allowed = new HashSet<>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            BlockPos p = center.offset(x, 0, z);
            if (supported(world, p) && world.hasChunkAt(p.above()) && world.getBlockState(p.above()).getCollisionShape(world, p.above()).isEmpty()
                    && world.getFluidState(p.above()).isEmpty()) allowed.add(p);
        }
        Set<BlockPos> result = new LinkedHashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        if (allowed.contains(center)) { result.add(center); queue.add(center); }
        while (!queue.isEmpty()) {
            BlockPos p = queue.removeFirst();
            // Process all four neighbors of this cell before taking the next cell.
            for (Direction next : Direction.Plane.HORIZONTAL) {
                BlockPos neighbor = p.relative(next);
                if (allowed.contains(neighbor) && result.add(neighbor)) queue.add(neighbor);
            }
        }
        return result;
    }
}
