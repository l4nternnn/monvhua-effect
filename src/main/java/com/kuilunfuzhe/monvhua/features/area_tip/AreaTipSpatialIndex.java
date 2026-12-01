package com.kuilunfuzhe.monvhua.features.area_tip;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/** Immutable broad phase. One leaf per area, independent of its block volume. Server thread only. */
final class AreaTipSpatialIndex {
    private final Node root;

    AreaTipSpatialIndex(List<AreaTipAreaStore.StoredArea> areas) {
        List<Node> leaves = new ArrayList<>(areas.size());
        for (int i = 0; i < areas.size(); i++) {
            var area = areas.get(i);
            BlockPos min = area.minBlock();
            BlockPos max = area.maxBlock();
            // Legacy entries may carry explicit bounds narrower than their exact block set.
            for (BlockPos block : area.blocks()) {
                min = new BlockPos(Math.min(min.getX(), block.getX()), Math.min(min.getY(), block.getY()), Math.min(min.getZ(), block.getZ()));
                max = new BlockPos(Math.max(max.getX(), block.getX()), Math.max(max.getY(), block.getY()), Math.max(max.getZ(), block.getZ()));
            }
            // Inclusive bounds: preserve the old point tests even exactly on a block face.
            leaves.add(new Node(min.getX(), min.getY(), min.getZ(),
                    max.getX() + 1.0, max.getY() + 1.0, max.getZ() + 1.0, i, area, null, null));
        }
        root = build(leaves, 0, leaves.size());
    }

    Optional<AreaTipAreaStore.StoredArea> first(AABB box, Predicate<AreaTipAreaStore.StoredArea> matches) {
        Node hit = first(root, box, matches, null);
        return hit == null ? Optional.empty() : Optional.of(hit.area);
    }

    LocalCandidates nearby(AABB coverage) {
        return new LocalCandidates(coverage, restrict(root, coverage));
    }

    /** Retains intersecting branches, sharing unchanged immutable subtrees with the main index. */
    private static Node restrict(Node node, AABB coverage) {
        if (node == null || !overlaps(node, coverage)) return null;
        if (node.area != null || encloses(coverage, node)) return node;
        Node left = restrict(node.left, coverage), right = restrict(node.right, coverage);
        if (left == node.left && right == node.right) return node;
        if (left == null) return right;
        if (right == null) return left;
        return new Node(Math.min(left.minX, right.minX), Math.min(left.minY, right.minY), Math.min(left.minZ, right.minZ),
                Math.max(left.maxX, right.maxX), Math.max(left.maxY, right.maxY), Math.max(left.maxZ, right.maxZ),
                Math.min(left.order, right.order), null, left, right);
    }

    static final class LocalCandidates {
        private final AABB coverage;
        private final Node root;

        private LocalCandidates(AABB coverage, Node root) {
            this.coverage = coverage;
            this.root = root;
        }

        boolean covers(AABB box) {
            return box.minX >= coverage.minX && box.maxX <= coverage.maxX
                    && box.minY >= coverage.minY && box.maxY <= coverage.maxY
                    && box.minZ >= coverage.minZ && box.maxZ <= coverage.maxZ;
        }

        Optional<AreaTipAreaStore.StoredArea> first(AABB box, Predicate<AreaTipAreaStore.StoredArea> matches) {
            if (!covers(box)) throw new IllegalArgumentException("Query outside cached coverage");
            Node hit = AreaTipSpatialIndex.first(root, box, matches, null);
            return hit == null ? Optional.empty() : Optional.of(hit.area);
        }

        double boundaryDistance(AABB box, double maximum) {
            if (!covers(box)) throw new IllegalArgumentException("Query outside cached coverage");
            // Uncached areas can be just beyond coverage, so never schedule using a larger clearance.
            double clearance = Math.min(Math.min(box.minX - coverage.minX, coverage.maxX - box.maxX),
                    Math.min(Math.min(box.minY - coverage.minY, coverage.maxY - box.maxY),
                            Math.min(box.minZ - coverage.minZ, coverage.maxZ - box.maxZ)));
            return nearestBoundary(root, box, Math.min(clearance, maximum));
        }

        int candidateCount() {
            return count(root);
        }

        private static int count(Node node) {
            return node == null ? 0 : node.area != null ? 1 : count(node.left) + count(node.right);
        }
    }

    private static double nearestBoundary(Node node, AABB box, double best) {
        if (node == null || best == 0 || gapSquared(node, box) >= best * best) return best;
        if (node.area != null) {
            double distance;
            if (!node.area.hasBlockSet() && node.area.hasExactBounds()
                    && box.minX >= node.minX && box.maxX <= node.maxX
                    && box.minY >= node.minY && box.maxY <= node.maxY
                    && box.minZ >= node.minZ && box.maxZ <= node.maxZ) {
                distance = Math.min(Math.min(box.minX - node.minX, node.maxX - box.maxX),
                        Math.min(Math.min(box.minY - node.minY, node.maxY - box.maxY),
                                Math.min(box.minZ - node.minZ, node.maxZ - box.maxZ)));
            } else {
                // An irregular shape may have boundaries anywhere inside its envelope: be conservative.
                distance = Math.sqrt(gapSquared(node, box));
            }
            return Math.min(best, distance);
        }
        Node near = gapSquared(node.left, box) <= gapSquared(node.right, box) ? node.left : node.right;
        Node far = near == node.left ? node.right : node.left;
        return nearestBoundary(far, box, nearestBoundary(near, box, best));
    }

    private static double gapSquared(Node node, AABB box) {
        double dx = Math.max(0, Math.max(node.minX - box.maxX, box.minX - node.maxX));
        double dy = Math.max(0, Math.max(node.minY - box.maxY, box.minY - node.maxY));
        double dz = Math.max(0, Math.max(node.minZ - box.maxZ, box.minZ - node.maxZ));
        return dx * dx + dy * dy + dz * dz;
    }

    private static boolean overlaps(Node node, AABB box) {
        return box.maxX >= node.minX && box.minX <= node.maxX
                && box.maxY >= node.minY && box.minY <= node.maxY
                && box.maxZ >= node.minZ && box.minZ <= node.maxZ;
    }

    private static boolean encloses(AABB box, Node node) {
        return box.minX <= node.minX && box.maxX >= node.maxX
                && box.minY <= node.minY && box.maxY >= node.maxY
                && box.minZ <= node.minZ && box.maxZ >= node.maxZ;
    }

    private static Node first(Node node, AABB box, Predicate<AreaTipAreaStore.StoredArea> matches, Node best) {
        if (node == null || (best != null && node.order >= best.order)
                || box.maxX < node.minX || box.minX > node.maxX
                || box.maxY < node.minY || box.minY > node.maxY
                || box.maxZ < node.minZ || box.minZ > node.maxZ) return best;
        if (node.area != null) return matches.test(node.area) ? node : best;
        Node earlier = node.left.order <= node.right.order ? node.left : node.right;
        Node later = earlier == node.left ? node.right : node.left;
        return first(later, box, matches, first(earlier, box, matches, best));
    }

    private static Node build(List<Node> nodes, int from, int to) {
        if (from == to) return null;
        if (to - from == 1) return nodes.get(from);
        double minX = Double.POSITIVE_INFINITY, minY = minX, minZ = minX;
        double maxX = Double.NEGATIVE_INFINITY, maxY = maxX, maxZ = maxX;
        for (int i = from; i < to; i++) {
            Node n = nodes.get(i);
            minX = Math.min(minX, n.minX); minY = Math.min(minY, n.minY); minZ = Math.min(minZ, n.minZ);
            maxX = Math.max(maxX, n.maxX); maxY = Math.max(maxY, n.maxY); maxZ = Math.max(maxZ, n.maxZ);
        }
        int axis = maxX - minX >= maxY - minY && maxX - minX >= maxZ - minZ ? 0
                : maxY - minY >= maxZ - minZ ? 1 : 2;
        nodes.subList(from, to).sort(Comparator.comparingDouble(n -> switch (axis) {
            case 0 -> n.minX + n.maxX;
            case 1 -> n.minY + n.maxY;
            default -> n.minZ + n.maxZ;
        }));
        int middle = (from + to) >>> 1;
        Node left = build(nodes, from, middle), right = build(nodes, middle, to);
        return new Node(minX, minY, minZ, maxX, maxY, maxZ,
                Math.min(left.order, right.order), null, left, right);
    }

    private record Node(double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
                        int order, AreaTipAreaStore.StoredArea area, Node left, Node right) {}
}
