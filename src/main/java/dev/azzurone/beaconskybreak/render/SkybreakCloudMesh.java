package dev.azzurone.beaconskybreak.render;

import dev.azzurone.beaconskybreak.BeaconScanner;

import java.util.ArrayList;
import java.util.List;

/**
 * CPU-side geometry generator for Beacon Skybreak's replacement cloud layer.
 *
 * The mesh is generated in world coordinates. Cloud density is deterministic
 * per cell, so moving the camera does not make the cloud pattern flicker.
 * Beacon openings are removed from the geometry itself, not painted over it.
 */
public final class SkybreakCloudMesh {
    private static final int CELL_SIZE = 4;
    private static final int CELLS_FROM_CAMERA = 32;
    private static final double CLOUD_THICKNESS = 1.25;
    private static final double BASE_HOLE_RADIUS = 10.0;
    private static final double MAX_HOLE_RADIUS = 20.0;
    private static final double RADIUS_PER_BLOCK = 0.025;

    private SkybreakCloudMesh() {}

    /**
     * Returns triangle vertices as xyz triples. The surface is camera-centred
     * for bounded geometry cost, but every cell is anchored to the world grid.
     */
    public static float[] build(double cameraX, double cameraZ, double cloudY,
                                List<BeaconScanner.BeaconColumn> beacons) {
        List<Float> vertices = new ArrayList<>();
        int centerCellX = (int) Math.floor(cameraX / CELL_SIZE);
        int centerCellZ = (int) Math.floor(cameraZ / CELL_SIZE);

        for (int x = centerCellX - CELLS_FROM_CAMERA; x <= centerCellX + CELLS_FROM_CAMERA; x++) {
            for (int z = centerCellZ - CELLS_FROM_CAMERA; z <= centerCellZ + CELLS_FROM_CAMERA; z++) {
                if (!isCloudCell(x, z)) continue;

                double x0 = (double) x * CELL_SIZE;
                double z0 = (double) z * CELL_SIZE;
                double x1 = x0 + CELL_SIZE;
                double z1 = z0 + CELL_SIZE;

                // Subdivide the tile so the circular boundary is smooth rather
                // than removing an entire large cloud tile at the hole edge.
                int subdivisions = 8;
                double step = CELL_SIZE / (double) subdivisions;
                for (int sx = 0; sx < subdivisions; sx++) {
                    for (int sz = 0; sz < subdivisions; sz++) {
                        double ax = x0 + sx * step;
                        double az = z0 + sz * step;
                        double bx = ax + step;
                        double bz = az + step;
                        if (insideAnyOpening((ax + bx) * 0.5, (az + bz) * 0.5, cloudY, beacons)) continue;

                        quad(vertices, ax, cloudY, az, bx, cloudY, bz);
                        quad(vertices, bx, cloudY - CLOUD_THICKNESS, bz,
                                ax, cloudY - CLOUD_THICKNESS, az);
                    }
                }
            }
        }

        float[] result = new float[vertices.size()];
        for (int i = 0; i < vertices.size(); i++) result[i] = vertices.get(i);
        return result;
    }

    private static boolean insideAnyOpening(double x, double z, double cloudY,
                                            List<BeaconScanner.BeaconColumn> beacons) {
        for (BeaconScanner.BeaconColumn beacon : beacons) {
            double dx = x - beacon.x();
            double dz = z - beacon.z();
            double verticalDistance = Math.max(0.0, cloudY - beacon.y());
            double radius = Math.min(MAX_HOLE_RADIUS,
                    BASE_HOLE_RADIUS + verticalDistance * RADIUS_PER_BLOCK);
            if (dx * dx + dz * dz < radius * radius) return true;
        }
        return false;
    }

    private static boolean isCloudCell(int x, int z) {
        // Two deterministic noise scales create broad cloud banks with gaps.
        double broad = valueNoise(x, z, 0x51A7L);
        double detail = valueNoise(x * 3, z * 3, 0xC10DL);
        return broad * 0.72 + detail * 0.28 > 0.43;
    }

    private static double valueNoise(int x, int z, long seed) {
        long n = seed ^ ((long) x * 0x9E3779B97F4A7C15L) ^ ((long) z * 0xC2B2AE3D27D4EB4FL);
        n ^= n >>> 30;
        n *= 0xBF58476D1CE4E5B9L;
        n ^= n >>> 27;
        n *= 0x94D049BB133111EBL;
        n ^= n >>> 31;
        return (n >>> 11) * 0x1.0p-53;
    }

    private static void quad(List<Float> out,
                             double x0, double y0, double z0,
                             double x1, double y1, double z1) {
        // Two triangles, with a consistent winding from above.
        vertex(out, x0, y0, z0);
        vertex(out, x1, y0, z0);
        vertex(out, x1, y1, z1);
        vertex(out, x0, y0, z0);
        vertex(out, x1, y1, z1);
        vertex(out, x0, y1, z1);
    }

    private static void vertex(List<Float> out, double x, double y, double z) {
        out.add((float) x);
        out.add((float) y);
        out.add((float) z);
    }
}
