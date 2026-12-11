package com.kuilunfuzhe.monvhua.features.evil_eyes;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import java.util.*;

record WallEyeRoute(List<Vec3> steps, Vec3 target, boolean complete) {
    private record Node(BlockPos pos, int cost, int priority) {}
    private static final Direction[] DIRECTIONS = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    static WallEyeRoute find(ClientLevel world, BlockPos start, BlockPos target, Direction face) {
        Vec3 center = Vec3.atCenterOf(target);
        Vec3 normal = face == null ? Vec3.ZERO : new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        Vec3 marker = center.add(normal.scale(.501));
        List<BlockPos> goals = new ArrayList<>();
        BlockPos approach = face == null ? target : target.relative(face);
        boolean exactGoal = face == null && stand(world, target);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) for (int y = -3; y <= 2; y++) {
            BlockPos p = approach.offset(x, y, z);
            if (exactGoal && !p.equals(target)) continue;
            if (!stand(world, p)) continue;
            Vec3 eyes = Vec3.atBottomCenterOf(p).add(0, 1.62, 0);
            if (face != null) {
                if (eyes.distanceToSqr(marker) > 16 || eyes.subtract(marker).dot(normal) <= 0) continue;
                var hit = world.clip(new net.minecraft.world.level.ClipContext(eyes, center,
                        net.minecraft.world.level.ClipContext.Block.OUTLINE,
                        net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.client.Minecraft.getInstance().player));
                if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK
                        || !hit.getBlockPos().equals(target) || hit.getDirection() != face) continue;
            }
            goals.add(p);
        }
        var destinations = new HashSet<>(goals);
        BlockPos root = start;
        if (!stand(world, root)) {
            if (stand(world, root.below())) root = root.below();
            else return new WallEyeRoute(List.of(Vec3.atBottomCenterOf(start)), marker, false);
        }
        BlockPos origin = root;
        BlockPos direct = goals.stream().min(Comparator.comparingDouble(origin::distSqr)).orElse(null);
        if (direct != null && direct.getY() == root.getY()) {
            var straight = straight(world, root, direct);
            if (straight != null) return new WallEyeRoute(straight, marker, true);
        }
        var queue = new PriorityQueue<Node>(Comparator.comparingInt(Node::priority));
        var costs = new HashMap<BlockPos, Integer>();
        var parents = new HashMap<BlockPos, BlockPos>();
        queue.add(new Node(root, 0, 0));
        costs.put(root, 0);
        BlockPos best = root;
        double nearest = best.distSqr(approach);
        for (int count = 0; !queue.isEmpty() && count < 3000; count++) {
            Node node = queue.remove();
            BlockPos p = node.pos;
            if (node.cost != costs.get(p)) continue;
            if (destinations.contains(p)) return new WallEyeRoute(path(parents, p), marker, true);
            if (p.distSqr(approach) < nearest) {
                best = p;
                nearest = p.distSqr(approach);
            }
            for (Direction direction : DIRECTIONS) {
                BlockPos next = p.relative(direction);
                if (!stand(world, next)) {
                    if (canStep(world, next) && clear(world, p.above(2)) && stand(world, next.above())) next = next.above();
                    else if (clear(world, next) && clear(world, next.above()) && stand(world, next.below())) next = next.below();
                    else continue;
                }
                if (Math.abs(next.getX() - start.getX()) > 32 || Math.abs(next.getZ() - start.getZ()) > 32
                        || Math.abs(next.getY() - start.getY()) > 16) continue;
                int cost = node.cost + (next.getY() == p.getY() ? 10 : 15);
                if (cost >= costs.getOrDefault(next, Integer.MAX_VALUE)) continue;
                costs.put(next, cost);
                parents.put(next, p);
                queue.add(new Node(next, cost, cost + 10 * next.distManhattan(approach)));
            }
        }
        return new WallEyeRoute(path(parents, best), marker, false);
    }

    private static List<Vec3> straight(ClientLevel world, BlockPos start, BlockPos end) {
        if (start.getX() != end.getX() && start.getZ() != end.getZ()) return null;
        if (start.distManhattan(end) > 32) return null;
        int dx = Integer.compare(end.getX(), start.getX()), dz = Integer.compare(end.getZ(), start.getZ());
        for (BlockPos p = start; !p.equals(end); p = p.offset(dx, 0, dz)) if (!stand(world, p)) return null;
        return List.of(Vec3.atBottomCenterOf(start), Vec3.atBottomCenterOf(end));
    }

    private static List<Vec3> path(Map<BlockPos, BlockPos> parents, BlockPos end) {
        List<Vec3> result = new ArrayList<>();
        for (BlockPos p = end; p != null; p = parents.get(p)) result.add(Vec3.atBottomCenterOf(p));
        Collections.reverse(result);
        return result;
    }

    private static boolean stand(ClientLevel world, BlockPos pos) {
        if (!clear(world, pos) || !clear(world, pos.above()) || world.isOutsideBuildHeight(pos.below())) return false;
        var below = world.getBlockState(pos.below());
        return below.getFluidState().isEmpty() && !below.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
                && !below.is(net.minecraft.world.level.block.Blocks.CAMPFIRE)
                && !below.is(net.minecraft.world.level.block.Blocks.SOUL_CAMPFIRE)
                && !below.getCollisionShape(world, pos.below()).isEmpty();
    }

    private static boolean clear(ClientLevel world, BlockPos pos) {
        if (world.isOutsideBuildHeight(pos) || !world.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) return false;
        var state = world.getBlockState(pos);
        return state.getFluidState().isEmpty() && !state.is(net.minecraft.world.level.block.Blocks.FIRE)
                && !state.is(net.minecraft.world.level.block.Blocks.SOUL_FIRE)
                && state.getCollisionShape(world, pos).isEmpty();
    }

    private static boolean canStep(ClientLevel world, BlockPos pos) {
        if (!world.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) return false;
        var state = world.getBlockState(pos);
        return state.getBlock() instanceof net.minecraft.world.level.block.StairBlock
                || state.getBlock() instanceof net.minecraft.world.level.block.SlabBlock
                && state.getValue(net.minecraft.world.level.block.SlabBlock.TYPE)
                        == net.minecraft.world.level.block.state.properties.SlabType.BOTTOM;
    }
}
