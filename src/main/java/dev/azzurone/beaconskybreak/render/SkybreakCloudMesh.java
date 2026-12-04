package dev.azzurone.beaconskybreak.render;

import dev.azzurone.beaconskybreak.BeaconScanner;
import java.util.List;

/**
 * Builds a lightweight, world-anchored volumetric cloud field.
 * Each cloud cell is a shaded cuboid; beacon openings remove whole cells
 * from the cloud volume rather than painting a transparent circle over it.
 */
public final class SkybreakCloudMesh {
    private static final int CELL = 16;
    private static final int CELLS_FROM_CAMERA = 32;
    private static final double BASE_HOLE_RADIUS = 80.0;
    private static final double MAX_HOLE_RADIUS = 192.0;
    private static final double RADIUS_PER_BLOCK = 0.18;
    private static final float HALF = CELL * 0.5f;
    private static final float HEIGHT = 7.0f;

    private SkybreakCloudMesh() {}

    /**
     * Returns interleaved vertices: x, y, z, r, g, b, a.
     * The active pipeline uses the vanilla position+color vertex format.
     */
    public static float[] build(double cameraX, double cameraZ, double cloudY,
                                List<BeaconScanner.BeaconColumn> beacons, double animationTime) {
        FloatBuilder out = new FloatBuilder(180_000);
        int centerX = (int) Math.floor(cameraX / CELL);
        int centerZ = (int) Math.floor(cameraZ / CELL);
        double driftX = animationTime * 0.012;
        double driftZ = animationTime * 0.006;

        for (int gx = centerX - CELLS_FROM_CAMERA; gx <= centerX + CELLS_FROM_CAMERA; gx++) {
            for (int gz = centerZ - CELLS_FROM_CAMERA; gz <= centerZ + CELLS_FROM_CAMERA; gz++) {
                double baseX = gx * CELL + driftX;
                double baseZ = gz * CELL + driftZ;

                for (int layer = 0; layer < 2; layer++) {
                    double sampleX = baseX + (layer == 0 ? 0 : 37.0);
                    double sampleZ = baseZ + (layer == 0 ? 0 : -29.0);
                    if (!isCloud(sampleX, sampleZ)) continue;

                    double y = cloudY + (layer == 0 ? -3.5 : 3.5);
                    if (insideOpening(baseX + HALF, baseZ + HALF, y, beacons)) continue;

                    float x0 = (float) baseX;
                    float x1 = x0 + CELL;
                    float z0 = (float) baseZ;
                    float z1 = z0 + CELL;
                    float y0 = (float) (y - HEIGHT * 0.5);
                    float y1 = (float) (y + HEIGHT * 0.5);
                    addCube(out, x0, y0, z0, x1, y1, z1);
                }
            }
        }
        return out.toArray();
    }

    private static boolean insideOpening(double x, double z, double cloudY,
                                         List<BeaconScanner.BeaconColumn> beacons) {
        for (BeaconScanner.BeaconColumn beacon : beacons) {
            double dx = x - beacon.x();
            double dz = z - beacon.z();
            double vertical = Math.max(0.0, cloudY - beacon.y());
            double radius = Math.min(MAX_HOLE_RADIUS, BASE_HOLE_RADIUS + vertical * RADIUS_PER_BLOCK);
            double safeRadius = radius + 11.4; // include the cell's half-diagonal
            if (dx * dx + dz * dz < safeRadius * safeRadius) return true;
        }
        return false;
    }

    private static boolean isCloud(double x, double z) {
        double broad = noise(x / 210.0, z / 210.0, 0x51A7L);
        double detail = noise(x / 78.0, z / 78.0, 0xC10DL);
        double wisps = noise(x / 34.0, z / 34.0, 0xBEEFL);
        return broad * 0.66 + detail * 0.27 + wisps * 0.07 > 0.48;
    }

    private static double noise(double x, double z, long seed) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        double fx = fade(x - ix), fz = fade(z - iz);
        double a = hash(ix, iz, seed), b = hash(ix + 1, iz, seed);
        double c = hash(ix, iz + 1, seed), d = hash(ix + 1, iz + 1, seed);
        return lerp(lerp(a, b, fx), lerp(c, d, fx), fz);
    }

    private static double fade(double t) { return t * t * (3.0 - 2.0 * t); }
    private static double lerp(double a, double b, double t) { return a + (b - a) * t; }

    private static double hash(int x, int z, long seed) {
        long n = seed ^ ((long) x * 0x9E3779B97F4A7C15L) ^ ((long) z * 0xC2B2AE3D27D4EB4FL);
        n ^= n >>> 30; n *= 0xBF58476D1CE4E5B9L;
        n ^= n >>> 27; n *= 0x94D049BB133111EBL;
        n ^= n >>> 31;
        return (n >>> 11) * 0x1.0p-53;
    }

    private static void addCube(FloatBuilder out, float x0, float y0, float z0,
                                float x1, float y1, float z1) {
        // Top, bottom, north, south, west, east. Each face has its own baked-in shade.
        quad(out, x0,y1,z0, x0,y1,z1, x1,y1,z1, x1,y1,z0, 0.96f);
        quad(out, x0,y0,z1, x0,y0,z0, x1,y0,z0, x1,y0,z1, 0.56f);
        quad(out, x1,y0,z0, x1,y1,z0, x0,y1,z0, x0,y0,z0, 0.78f);
        quad(out, x0,y0,z1, x0,y1,z1, x1,y1,z1, x1,y0,z1, 0.82f);
        quad(out, x0,y0,z0, x0,y1,z0, x0,y1,z1, x0,y0,z1, 0.72f);
        quad(out, x1,y0,z1, x1,y1,z1, x1,y1,z0, x1,y0,z0, 0.76f);
    }

    private static void quad(FloatBuilder out,
                             float ax,float ay,float az, float bx,float by,float bz,
                             float cx,float cy,float cz, float dx,float dy,float dz,
                             float shade) {
        vertex(out,ax,ay,az,shade); vertex(out,bx,by,bz,shade); vertex(out,cx,cy,cz,shade);
        vertex(out,ax,ay,az,shade); vertex(out,cx,cy,cz,shade); vertex(out,dx,dy,dz,shade);
    }

    private static void vertex(FloatBuilder out, float x,float y,float z,float shade) {
        out.add(x); out.add(y); out.add(z);
        out.add(0.96f * shade); out.add(0.98f * shade); out.add(1.0f * shade); out.add(0.88f);
    }

    private static final class FloatBuilder {
        private float[] values;
        private int size;
        FloatBuilder(int capacity) { values = new float[capacity]; }
        void add(float value) {
            if (size == values.length) {
                float[] next = new float[values.length + (values.length >> 1) + 64];
                System.arraycopy(values, 0, next, 0, size);
                values = next;
            }
            values[size++] = value;
        }
        float[] toArray() {
            float[] result = new float[size];
            System.arraycopy(values, 0, result, 0, size);
            return result;
        }
    }
}
