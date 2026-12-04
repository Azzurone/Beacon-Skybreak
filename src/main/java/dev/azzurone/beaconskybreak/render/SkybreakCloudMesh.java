package dev.azzurone.beaconskybreak.render;

import dev.azzurone.beaconskybreak.BeaconScanner;
import java.util.List;

/**
 * Generates a world-anchored, animated cloud volume.
 *
 * The mesh is built as exposed surfaces rather than independent cubes:
 * internal faces are omitted, which greatly reduces geometry and upload cost.
 */
public final class SkybreakCloudMesh {
    private static final int CELL = 16;
    private static final int CELLS_FROM_CAMERA = 20;
    private static final double BASE_HOLE_RADIUS = 80.0;
    private static final double MAX_HOLE_RADIUS = 192.0;
    private static final double RADIUS_PER_BLOCK = 0.18;
    private static final float CLOUD_THICKNESS = 5.0f;
    private static final double DENSITY_THRESHOLD = 0.485;

    private SkybreakCloudMesh() {}

    /**
     * Interleaved position + RGBA vertices. Only exposed cloud surfaces are emitted.
     */
    public static float[] build(int cloudColor, double cameraX, double cameraZ, double cloudY,
                                List<BeaconScanner.BeaconColumn> beacons, double animationTime) {
        float colorR = ((cloudColor >>> 16) & 255) / 255.0f;
        float colorG = ((cloudColor >>> 8) & 255) / 255.0f;
        float colorB = (cloudColor & 255) / 255.0f;
        float colorAlpha = ((cloudColor >>> 24) & 255) / 255.0f;
        int side = CELLS_FROM_CAMERA * 2 + 1;
        int centerX = (int) Math.floor(cameraX / CELL);
        int centerZ = (int) Math.floor(cameraZ / CELL);
        double driftX = animationTime * 0.012;
        double driftZ = animationTime * 0.006;

        boolean[][][] occupied = new boolean[2][side][side];
        float[][][] alpha = new float[2][side][side];
        float[][][] topY = new float[2][side][side];
        double[][] worldX = new double[side][side];
        double[][] worldZ = new double[side][side];

        for (int ix = 0; ix < side; ix++) {
            int gx = centerX + ix - CELLS_FROM_CAMERA;
            for (int iz = 0; iz < side; iz++) {
                int gz = centerZ + iz - CELLS_FROM_CAMERA;
                double x = gx * CELL + driftX;
                double z = gz * CELL + driftZ;
                worldX[ix][iz] = x;
                worldZ[ix][iz] = z;

                for (int layer = 0; layer < 2; layer++) {
                    double sampleX = x + (layer == 0 ? 0.0 : 37.0);
                    double sampleZ = z + (layer == 0 ? 0.0 : -29.0);
                    double warpX = (noise(sampleX / 145.0, sampleZ / 145.0, 0xA71L) - 0.5) * 42.0;
                    double warpZ = (noise(sampleX / 145.0, sampleZ / 145.0, 0xB31L) - 0.5) * 42.0;
                    double density = density(sampleX + warpX, sampleZ + warpZ);
                    if (density <= DENSITY_THRESHOLD) continue;

                    double centerCloudY = cloudY + (layer == 0 ? -3.0 : 3.0);
                    if (insideOpening(x + CELL * 0.5, z + CELL * 0.5, centerCloudY, beacons)) continue;

                    occupied[layer][ix][iz] = true;
                    double coverage = clamp((density - DENSITY_THRESHOLD) / 0.22, 0.0, 1.0);
                    double distance = Math.sqrt(square(x + CELL * 0.5 - cameraX) + square(z + CELL * 0.5 - cameraZ));
                    double distanceFade = 1.0 - smoothstep(225.0, 315.0, distance);
                    alpha[layer][ix][iz] = (float) ((0.46 + coverage * 0.34) * distanceFade);
                    double bulge = (noise(sampleX / 58.0, sampleZ / 58.0, 0xC10DL) - 0.5) * 2.4;
                    topY[layer][ix][iz] = (float) (centerCloudY + bulge);
                }
            }
        }

        FloatBuilder out = new FloatBuilder(240_000);
        for (int layer = 0; layer < 2; layer++) {
            for (int ix = 0; ix < side; ix++) {
                for (int iz = 0; iz < side; iz++) {
                    if (!occupied[layer][ix][iz]) continue;
                    float x0 = (float) worldX[ix][iz];
                    float x1 = x0 + CELL;
                    float z0 = (float) worldZ[ix][iz];
                    float z1 = z0 + CELL;
                    float y = topY[layer][ix][iz];
                    float a = alpha[layer][ix][iz];
                    float y00 = cornerHeight(cloudY, layer, x0, z0, animationTime);
                    float y10 = cornerHeight(cloudY, layer, x1, z0, animationTime);
                    float y11 = cornerHeight(cloudY, layer, x1, z1, animationTime);
                    float y01 = cornerHeight(cloudY, layer, x0, z1, animationTime);

                    // Top surface. Shared world-space noise makes adjacent tiles join smoothly.
                    quad(out, x0,y00,z0, x0,y01,z1, x1,y11,z1, x1,y10,z0, 0.98f, a * colorAlpha, colorR, colorG, colorB);

                    // Only emit exposed side walls; never generate internal cube faces.
                    if (ix == 0 || !occupied[layer][ix - 1][iz])
                        quad(out, x0,y00,z0, x0,y00-CLOUD_THICKNESS,z0, x0,y01-CLOUD_THICKNESS,z1, x0,y01,z1, 0.76f, a * 0.82f * colorAlpha, colorR, colorG, colorB);
                    if (ix == side - 1 || !occupied[layer][ix + 1][iz])
                        quad(out, x1,y10,z0, x1,y11,z1, x1,y11-CLOUD_THICKNESS,z1, x1,y10-CLOUD_THICKNESS,z0, 0.78f, a * 0.82f * colorAlpha, colorR, colorG, colorB);
                    if (iz == 0 || !occupied[layer][ix][iz - 1])
                        quad(out, x0,y00,z0, x1,y10,z0, x1,y10-CLOUD_THICKNESS,z0, x0,y00-CLOUD_THICKNESS,z0, 0.72f, a * 0.78f * colorAlpha, colorR, colorG, colorB);
                    if (iz == side - 1 || !occupied[layer][ix][iz + 1])
                        quad(out, x0,y01,z1, x0,y01-CLOUD_THICKNESS,z1, x1,y11-CLOUD_THICKNESS,z1, x1,y11,z1, 0.80f, a * 0.78f * colorAlpha, colorR, colorG, colorB);
                }
            }
        }
        return out.toArray();
    }

    private static float cornerHeight(double cloudY, int layer, double x, double z, double time) {
        double offset = layer == 0 ? -3.0 : 3.0;
        double driftX = time * 0.012;
        double driftZ = time * 0.006;
        double n = noise((x + driftX) / 58.0, (z + driftZ) / 58.0, 0xC10DL);
        return (float) (cloudY + offset + (n - 0.5) * 2.4);
    }

    private static boolean insideOpening(double x, double z, double cloudY,
                                         List<BeaconScanner.BeaconColumn> beacons) {
        for (BeaconScanner.BeaconColumn beacon : beacons) {
            double dx = x - beacon.x();
            double dz = z - beacon.z();
            double vertical = Math.max(0.0, cloudY - beacon.y());
            double radius = Math.min(MAX_HOLE_RADIUS, BASE_HOLE_RADIUS + vertical * RADIUS_PER_BLOCK);
            double safeRadius = radius + CELL * 0.72;
            if (dx * dx + dz * dz < safeRadius * safeRadius) return true;
        }
        return false;
    }

    private static double density(double x, double z) {
        double broad = noise(x / 210.0, z / 210.0, 0x51A7L);
        double detail = noise(x / 78.0, z / 78.0, 0xC10DL);
        double wisps = noise(x / 34.0, z / 34.0, 0xBEEFL);
        return broad * 0.66 + detail * 0.27 + wisps * 0.07;
    }

    private static double noise(double x, double z, long seed) {
        int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
        double fx = fade(x - ix), fz = fade(z - iz);
        double a = hash(ix, iz, seed), b = hash(ix + 1, iz, seed);
        double c = hash(ix, iz + 1, seed), d = hash(ix + 1, iz + 1, seed);
        return lerp(lerp(a, b, fx), lerp(c, d, fx), fz);
    }

    private static double hash(int x, int z, long seed) {
        long n = seed ^ ((long) x * 0x9E3779B97F4A7C15L) ^ ((long) z * 0xC2B2AE3D27D4EB4FL);
        n ^= n >>> 30; n *= 0xBF58476D1CE4E5B9L;
        n ^= n >>> 27; n *= 0x94D049BB133111EBL;
        n ^= n >>> 31;
        return (n >>> 11) * 0x1.0p-53;
    }

    private static double fade(double t) { return t * t * (3.0 - 2.0 * t); }
    private static double lerp(double a, double b, double t) { return a + (b - a) * t; }
    private static double square(double v) { return v * v; }
    private static double clamp(double v, double min, double max) { return Math.max(min, Math.min(max, v)); }
    private static double smoothstep(double edge0, double edge1, double x) {
        double t = clamp((x - edge0) / (edge1 - edge0), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    private static void quad(FloatBuilder out,
                             float ax,float ay,float az, float bx,float by,float bz,
                             float cx,float cy,float cz, float dx,float dy,float dz,
                             float shade, float alpha, float red, float green, float blue) {
        vertex(out,ax,ay,az,shade,alpha,red,green,blue); vertex(out,bx,by,bz,shade,alpha,red,green,blue); vertex(out,cx,cy,cz,shade,alpha,red,green,blue);
        vertex(out,ax,ay,az,shade,alpha,red,green,blue); vertex(out,cx,cy,cz,shade,alpha,red,green,blue); vertex(out,dx,dy,dz,shade,alpha,red,green,blue);
    }

    private static void vertex(FloatBuilder out, float x,float y,float z,float shade,float alpha,float red,float green,float blue) {
        out.add(x); out.add(y); out.add(z);
        out.add(red * shade); out.add(green * shade); out.add(blue * shade); out.add(alpha);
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
