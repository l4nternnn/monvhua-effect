package com.kuilunfuzhe.monvhua.features.swing;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A single immutable pose shared by rendering, ray queries and collision calculations. */
public record SwingStructureSpace(SwingStructure structure, Vec3 pivot, float angle, boolean zAxis) {
    public Vec3 toWorld(Vec3 point) { return SwingTransform.localToWorld(point, pivot, angle, zAxis); }
    public Vec3 toLocal(Vec3 point) { return SwingTransform.rotate(point.subtract(pivot), -angle, zAxis); }
    public AABB bounds() { return transformBounds(structure.geometry().bounds); }

    public AABB transformBounds(AABB box) {
        Vec3 center = toWorld(box.getCenter());
        double c = Math.abs(Math.cos(angle)), s = Math.abs(Math.sin(angle));
        double x = box.getXsize() * .5, y = box.getYsize() * .5, z = box.getZsize() * .5;
        double hx = zAxis ? c * x + s * y : x;
        double hy = zAxis ? s * x + c * y : c * y + s * z;
        double hz = zAxis ? z : s * y + c * z;
        return new AABB(center.x - hx, center.y - hy, center.z - hz,
                center.x + hx, center.y + hy, center.z + hz);
    }

    public Optional<Hit> raycast(Vec3 start, Vec3 end) {
        // BlockView shapes use block corners; the swing pivot uses block centers.
        Vec3 localStart = toLocal(start).add(.5, .5, .5);
        Vec3 localEnd = toLocal(end).add(.5, .5, .5);
        Hit nearest = null;
        double best = Double.POSITIVE_INFINITY;
        for (Part part : structure.geometry().parts) {
            var hit = part.outline.clip(localStart, localEnd, part.pos);
            if (hit == null) continue;
            double distance = localStart.distanceToSqr(hit.getLocation());
            if (distance >= best) continue;
            best = distance;
            Vec3 localPoint = hit.getLocation().subtract(.5, .5, .5);
            nearest = new Hit(part.pos, hit.getDirection(), localPoint, toWorld(localPoint), part.seat);
        }
        return Optional.ofNullable(nearest);
    }

    /** Bounded voxel approximation of rotated cuboids; never a union of the entire structure. */
    public List<AABB> collisionBoxes(AABB query) {
        ArrayList<AABB> result = new ArrayList<>();
        for (Part part : structure.geometry().parts) {
            if (query != null && !transformBounds(part.bounds).intersects(query)) continue;
            List<AABB> cells = Math.abs(angle) < 1.0e-7 ? part.collisions : (zAxis ? part.zCells : part.xCells);
            for (AABB cell : cells) {
                AABB world = transformBounds(cell);
                if (query == null || world.intersects(query)) result.add(world);
            }
        }
        return result;
    }

    public record Hit(BlockPos block, Direction localFace, Vec3 localPoint, Vec3 worldPoint, int seat) { }

    private record Part(BlockPos pos, VoxelShape outline, int seat, AABB bounds,
                        List<AABB> collisions, List<AABB> xCells, List<AABB> zCells) { }

    public static final class Geometry {
        private final List<Part> parts;
        private final AABB bounds;
        Geometry(SwingStructure structure) {
            int bottom = structure.seatBlocks().stream().mapToInt(b -> b.localPos().getY()).min().orElse(Integer.MIN_VALUE);
            ArrayList<Part> built = new ArrayList<>();
            AABB total = structure.localBounds();
            int seat = 0;
            for (SwingBlock block : structure.blocks()) {
                BlockPos pos = block.localPos();
                var outline = block.state().getShape(structure.blockWorld(), pos);
                List<AABB> collisions = block.state().getCollisionShape(structure.blockWorld(), pos).toAabbs()
                        .stream().map(b -> b.move(pos.getX() - .5, pos.getY() - .5, pos.getZ() - .5)).toList();
                int slot = SwingBlockRoles.seat(block.state()) && pos.getY() == bottom && !outline.isEmpty() ? seat++ : -1;
                AABB bounds = new AABB(pos).move(-.5, -.5, -.5);
                for (AABB box : collisions) bounds = bounds.minmax(box);
                if (!outline.isEmpty()) bounds = bounds.minmax(outline.bounds().move(pos.getX() - .5, pos.getY() - .5, pos.getZ() - .5));
                total = total.minmax(bounds);
                double cellSize = slot >= 0 ? 1.0 / 16.0 : 1.0 / 8.0;
                built.add(new Part(pos, outline, slot, bounds, collisions,
                        subdivide(collisions, false, cellSize), subdivide(collisions, true, cellSize)));
            }
            parts = List.copyOf(built);
            bounds = total;
        }
    }

    private static List<AABB> subdivide(List<AABB> boxes, boolean zAxis, double size) {
        ArrayList<AABB> cells = new ArrayList<>();
        for (AABB box : boxes) {
            int nx = zAxis ? Math.max(1, (int) Math.ceil(box.getXsize() / size)) : 1;
            int ny = Math.max(1, (int) Math.ceil(box.getYsize() / size));
            int nz = zAxis ? 1 : Math.max(1, (int) Math.ceil(box.getZsize() / size));
            for (int x = 0; x < nx; x++) for (int y = 0; y < ny; y++) for (int z = 0; z < nz; z++) {
                cells.add(new AABB(Mth.lerp(x / (double) nx, box.minX, box.maxX),
                        Mth.lerp(y / (double) ny, box.minY, box.maxY), Mth.lerp(z / (double) nz, box.minZ, box.maxZ),
                        Mth.lerp((x + 1.0) / nx, box.minX, box.maxX), Mth.lerp((y + 1.0) / ny, box.minY, box.maxY),
                        Mth.lerp((z + 1.0) / nz, box.minZ, box.maxZ)));
            }
        }
        return List.copyOf(cells);
    }
}
