package dev.azzurone.beaconskybreak.render;

import dev.azzurone.beaconskybreak.BeaconScanner;
import java.util.ArrayList;
import java.util.List;

/** Builds camera-centred, world-anchored cloud geometry with real beacon openings. */
public final class SkybreakCloudMesh {
    private static final int CELL_SIZE = 8;
    private static final int CELLS_FROM_CAMERA = 18;
    private static final int SUBDIVISIONS = 4;
    private static final double BASE_HOLE_RADIUS = 10.0;
    private static final double MAX_HOLE_RADIUS = 20.0;
    private static final double RADIUS_PER_BLOCK = 0.025;

    private SkybreakCloudMesh() {}

    /** Returns triangle vertices as xyz triples in world coordinates. */
    public static float[] build(double cameraX, double cameraZ, double cloudY,
                                List<BeaconScanner.BeaconColumn> beacons) {
        List<Float> vertices = new ArrayList<>();
        int centerCellX = (int) Math.floor(cameraX / CELL_SIZE);
        int centerCellZ = (int) Math.floor(cameraZ / CELL_SIZE);
        double step = CELL_SIZE / (double) SUBDIVISIONS;

        for (int x = centerCellX - CELLS_FROM_CAMERA; x <= centerCellX + CELLS_FROM_CAMERA; x++) {
            for (int z = centerCellZ - CELLS_FROM_CAMERA; z <= centerCellZ + CELLS_FROM_CAMERA; z++) {
                if (!isCloudCell(x, z)) continue;
                double x0 = (double) x * CELL_SIZE;
                double z0 = (double) z * CELL_SIZE;
                for (int sx = 0; sx < SUBDIVISIONS; sx++) {
                    for (int sz = 0; sz < SUBDIVISIONS; sz++) {
                        double ax = x0 + sx * step;
                        double az = z0 + sz * step;
                        double bx = ax + step;
                        double bz = az + step;
                        if (insideAnyOpening((ax + bx) * 0.5, (az + bz) * 0.5, cloudY, beacons)) continue;
                        triangle(vertices, ax, cloudY, az, bx, cloudY, az, bx, cloudY, bz);
                        triangle(vertices, ax, cloudY, az, bx, cloudY, bz, ax, cloudY, bz);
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
            double radius = Math.min(MAX_HOLE_RADIUS, BASE_HOLE_RADIUS + verticalDistance * RADIUS_PER_BLOCK);
            if (dx * dx + dz * dz < radius * radius) return true;
        }
        return false;
    }

    private static boolean isCloudCell(int x, int z) {
        double broad = valueNoise(x, z, 0x51A7L);
        double detail = valueNoise(x * 3, z * 3, 0xC10DL);
        return broad * 0.78 + detail * 0.22 > 0.43;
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

    private static void triangle(List<Float> out, double ax, double ay, double az,
                                 double bx, double by, double bz, double cx, double cy, double cz) {
        vertex(out, ax, ay, az);
        vertex(out, bx, by, bz);
        vertex(out, cx, cy, cz);
    }

    private static void vertex(List<Float> out, double x, double y, double z) {
        out.add((float) x);
        out.add((float) y);
        out.add((float) z);
    }
}
