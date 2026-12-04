package dev.azzurone.beaconskybreak.render;

import dev.azzurone.beaconskybreak.BeaconScanner;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates a moving, world-anchored cloud field. Beacon openings are cut from
 * the generated geometry itself, rather than drawn as a screen-space overlay.
 */
public final class SkybreakCloudMesh {
    private static final int CELL_SIZE = 16;
    private static final int CELLS_FROM_CAMERA = 48;
    private static final int SUBDIVISIONS = 2;
    private static final double BASE_HOLE_RADIUS = 80.0;
    private static final double MAX_HOLE_RADIUS = 192.0;
    private static final double RADIUS_PER_BLOCK = 0.18;

    private SkybreakCloudMesh() {}

    /** Returns triangle vertices as xyz triples in world coordinates. */
    public static float[] build(double cameraX, double cameraZ, double cloudY,
                                List<BeaconScanner.BeaconColumn> beacons, double animationTime) {
        List<Float> vertices = new ArrayList<>(220_000);
        int centerCellX = (int) Math.floor(cameraX / CELL_SIZE);
        int centerCellZ = (int) Math.floor(cameraZ / CELL_SIZE);
        double step = CELL_SIZE / (double) SUBDIVISIONS;

        // Slow diagonal drift keeps the field animated while retaining a stable world scale.
        double driftX = animationTime * 0.018;
        double driftZ = animationTime * 0.009;

        for (int x = centerCellX - CELLS_FROM_CAMERA; x <= centerCellX + CELLS_FROM_CAMERA; x++) {
            for (int z = centerCellZ - CELLS_FROM_CAMERA; z <= centerCellZ + CELLS_FROM_CAMERA; z++) {
                double x0 = (double) x * CELL_SIZE;
                double z0 = (double) z * CELL_SIZE;
                for (int sx = 0; sx < SUBDIVISIONS; sx++) {
                    for (int sz = 0; sz < SUBDIVISIONS; sz++) {
                        double ax = x0 + sx * step;
                        double az = z0 + sz * step;
                        double bx = ax + step;
                        double bz = az + step;
                        double cx = (ax + bx) * 0.5;
                        double cz = (az + bz) * 0.5;
                        if (!isCloud(cx + driftX, cz + driftZ)) continue;
                        if (insideAnyOpening(cx, cz, cloudY, beacons)) continue;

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
            double radius = Math.min(MAX_HOLE_RADIUS,
                    BASE_HOLE_RADIUS + verticalDistance * RADIUS_PER_BLOCK);
            if (dx * dx + dz * dz < radius * radius) return true;
        }
        return false;
    }

    private static boolean isCloud(double x, double z) {
        double broad = smoothNoise(x / 190.0, z / 190.0, 0x51A7L);
        double detail = smoothNoise(x / 62.0, z / 62.0, 0xC10DL);
        double wisps = smoothNoise(x / 28.0, z / 28.0, 0xBEEFL);
        return broad * 0.68 + detail * 0.25 + wisps * 0.07 > 0.49;
    }

    private static double smoothNoise(double x, double z, long seed) {
        int x0 = (int) Math.floor(x);
        int z0 = (int) Math.floor(z);
        double fx = fade(x - x0);
        double fz = fade(z - z0);
        double a = hash(x0, z0, seed);
        double b = hash(x0 + 1, z0, seed);
        double c = hash(x0, z0 + 1, seed);
        double d = hash(x0 + 1, z0 + 1, seed);
        return lerp(lerp(a, b, fx), lerp(c, d, fx), fz);
    }

    private static double fade(double t) {
        return t * t * (3.0 - 2.0 * t);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double hash(int x, int z, long seed) {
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