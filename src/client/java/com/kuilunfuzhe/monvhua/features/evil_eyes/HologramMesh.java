package com.kuilunfuzhe.monvhua.features.evil_eyes;

import java.util.ArrayList;
import java.util.List;

/** Builds axis-aligned rectangles from a client-thread snapshot, with no world or render access. */
record HologramMesh(List<Face> faces, List<Edge> edges, int cellSize, int width, int height) {
    static final int TILE_SIZE = 16;
    static final int WIDTH = 64;
    static final int HEIGHT = 32;
    static final int VOLUME = WIDTH * WIDTH * HEIGHT;
    static final byte HIDDEN = -1;
    private static final int FACE_BUDGET = 10_000;

    // axis is the plane normal, u and v are the following axes in X/Y/Z order.
    record Face(int axis, int sign, int plane, int u, int v, int width, int height, int material) {}

    // An edge is a run of cells along one side of a greedy face.
    record Edge(Face face, boolean alongU, boolean highSide, int start, int end) {}

    static HologramMesh build(byte[] voxels, int roof) {
        return build(voxels, 64, 32, roof);
    }

    static HologramMesh buildTile(byte[] padded, int paddedSize, int border) {
        // Keep neighboring tiles on the same voxel grid even in dense terrain.
        List<Face> faces = mesh(padded, paddedSize, paddedSize, paddedSize, 1, Integer.MAX_VALUE);
        List<Face> clipped = new ArrayList<>();
        for (Face face : faces) {
            int solid = face.plane - (face.sign > 0 ? 1 : 0);
            if (solid < border || solid >= border + TILE_SIZE) continue;
            int startU = Math.max(border, face.u);
            int startV = Math.max(border, face.v);
            int endU = Math.min(border + TILE_SIZE, face.u + face.width);
            int endV = Math.min(border + TILE_SIZE, face.v + face.height);
            if (endU <= startU || endV <= startV) continue;
            clipped.add(new Face(face.axis, face.sign, face.plane - border, startU - border, startV - border,
                    endU - startU, endV - startV, face.material));
        }
        return new HologramMesh(List.copyOf(clipped),
                structureEdges(clipped, padded, paddedSize, paddedSize, 1, border),
                1, TILE_SIZE, TILE_SIZE);
    }

    static HologramMesh build(byte[] voxels, int width, int height, int roof) {
        int cellSize = 1;
        int sampleSize = width;
        int sampleRoof = roof;
        byte[] samples = voxels;
        List<Face> faces = mesh(voxels, width, height, roof, 1, FACE_BUDGET);
        if (faces == null) {
            cellSize = 2;
            int size = width / 2;
            int coarseHeight = height / 2;
            byte[] coarse = new byte[size * size * coarseHeight];
            for (int y = 0; y < roof; y++) {
                for (int z = 0; z < width; z++) {
                    for (int x = 0; x < width; x++) {
                        int index = index(x / 2, y / 2, z / 2, size);
                        coarse[index] = mergeVoxels(coarse[index], voxels[index(x, y, z, width)]);
                    }
                }
            }
            sampleSize = size;
            sampleRoof = (roof + 1) / 2;
            samples = coarse;
            faces = mesh(samples, sampleSize, coarseHeight, sampleRoof, cellSize, FACE_BUDGET);
            if (faces == null) {
                cellSize = 4;
                byte[] low = new byte[(size / 2) * (size / 2) * (coarseHeight / 2)];
                for (int y = 0; y < coarseHeight; y++) {
                    for (int z = 0; z < size; z++) {
                        for (int x = 0; x < size; x++) {
                            int index = index(x / 2, y / 2, z / 2, size / 2);
                            low[index] = mergeVoxels(low[index], coarse[index(x, y, z, size)]);
                        }
                    }
                }
                sampleSize = size / 2;
                sampleRoof = (roof + 3) / 4;
                samples = low;
                faces = mesh(samples, sampleSize, coarseHeight / 2, sampleRoof, cellSize, Integer.MAX_VALUE);
            }
        }
        return new HologramMesh(List.copyOf(faces),
                structureEdges(faces, samples, sampleSize, sampleRoof, cellSize, 0), cellSize, width, height);
    }

    private static List<Edge> structureEdges(List<Face> faces, byte[] samples, int size, int roof, int step, int border) {
        List<Edge> edges = new ArrayList<>();
        int[] point = new int[3];
        for (Face face : faces) {
            edgeRuns(edges, face, true, false, samples, size, roof, step, border, point);
            edgeRuns(edges, face, true, true, samples, size, roof, step, border, point);
            edgeRuns(edges, face, false, false, samples, size, roof, step, border, point);
            edgeRuns(edges, face, false, true, samples, size, roof, step, border, point);
        }
        return List.copyOf(edges);
    }

    private static void edgeRuns(List<Edge> edges, Face face, boolean alongU, boolean highSide,
                                 byte[] samples, int size, int roof, int step, int border, int[] point) {
        int uAxis = (face.axis + 1) % 3;
        int vAxis = (face.axis + 2) % 3;
        int along = alongU ? uAxis : vAxis;
        int across = alongU ? vAxis : uAxis;
        int start = (alongU ? face.u : face.v) / step + border;
        int length = alongU ? face.width : face.height;
        int side = (alongU ? face.v : face.u) / step + border;
        int span = (alongU ? face.height : face.width) / step;
        point[across] = highSide ? side + span : side - 1;
        int inside = face.plane / step + border - (face.sign > 0 ? 1 : 0);
        int run = -1;
        for (int offset = 0; offset < length; offset += step) {
            point[along] = start + offset / step;
            point[face.axis] = inside;
            boolean adjoiningSolid = occupied(samples, point, size, roof);
            point[face.axis] = inside + face.sign;
            boolean adjoiningAir = !occupied(samples, point, size, roof);
            // A face of the same orientation continues across a coplanar seam, even if its material changes.
            if (adjoiningSolid && adjoiningAir) {
                if (run >= 0) edges.add(new Edge(face, alongU, highSide, run, offset));
                run = -1;
            } else if (run < 0) {
                run = offset;
            }
        }
        if (run >= 0) edges.add(new Edge(face, alongU, highSide, run, length));
    }

    private static boolean occupied(byte[] samples, int[] point, int size, int roof) {
        int x = point[0];
        int y = point[1];
        int z = point[2];
        return x >= 0 && x < size && y >= 0 && y < roof && z >= 0 && z < size
                && samples[index(x, y, z, size)] > 0;
    }

    private static List<Face> mesh(byte[] data, int size, int height, int roof, int scale, int limit) {
        int[] dimensions = {size, height, size};
        int[] point = new int[3];
        List<Face> faces = new ArrayList<>();
        for (int axis = 0; axis < 3; axis++) {
            int u = (axis + 1) % 3;
            int v = (axis + 2) % 3;
            int stride = dimensions[u];
            int rows = dimensions[v];
            int[] mask = new int[stride * rows];
            for (int slice = 0; slice <= dimensions[axis]; slice++) {
                for (int row = 0; row < rows; row++) {
                    point[v] = row;
                    for (int col = 0; col < stride; col++) {
                        point[u] = col;
                        point[axis] = slice - 1;
                        int back = slice == 0 ? 0 : voxel(data, point, size, roof);
                        point[axis] = slice;
                        int front = slice == dimensions[axis] ? 0 : voxel(data, point, size, roof);
                        mask[row * stride + col] = front == 0 ? back : back == 0 ? -front : 0;
                    }
                }
                for (int row = 0; row < rows; row++) {
                    for (int col = 0; col < stride; col++) {
                        int material = mask[row * stride + col];
                        if (material == 0) continue;
                        int w = 1;
                        while (col + w < stride && mask[row * stride + col + w] == material) w++;
                        int h = 1;
                        while (row + h < rows && matches(mask, (row + h) * stride + col, w, material)) h++;
                        for (int r = 0; r < h; r++) {
                            java.util.Arrays.fill(mask, (row + r) * stride + col, (row + r) * stride + col + w, 0);
                        }
                        faces.add(new Face(axis, Integer.signum(material), slice * scale, col * scale, row * scale,
                                w * scale, h * scale, Math.abs(material)));
                        if (faces.size() > limit) return null;
                    }
                }
            }
        }
        return faces;
    }

    private static boolean matches(int[] mask, int start, int width, int material) {
        for (int col = 0; col < width; col++) if (mask[start + col] != material) return false;
        return true;
    }

    private static int voxel(byte[] data, int[] point, int width, int roof) {
        return point[1] >= roof ? 0 : Math.max(0, data[index(point[0], point[1], point[2], width)]);
    }

    private static byte mergeVoxels(byte first, byte second) {
        // A coarse cell is safe to show only if every cell it covers was revealed.
        if (first == HIDDEN || second == HIDDEN) return HIDDEN;
        return (byte) Math.max(first, second);
    }

    static int index(int x, int y, int z, int width) {
        return (y * width + z) * width + x;
    }
}
