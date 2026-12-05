package dev.azzurone.beaconskybreak;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/** Client-side beacon snapshot consumed by Iris' per-frame shader uniforms. */
public final class BeaconSkybreakData {
    public static final int MAX_BEACONS = 32;
    private static final int SCAN_INTERVAL_TICKS = 10;

    private static Object lastLevel;
    private static int ticksUntilScan;
    private static List<BeaconScanner.BeaconColumn> activeBeacons = List.of();
    private static volatile float[] uniformData = new float[MAX_BEACONS * 4];
    private static volatile int beaconCount;

    private BeaconSkybreakData() {}

    public static void tick(Minecraft client) {
        if (client.level == null || client.player == null) {
            lastLevel = null;
            activeBeacons = List.of();
            beaconCount = 0;
            uniformData = new float[MAX_BEACONS * 4];
            ticksUntilScan = 0;
            return;
        }

        boolean worldChanged = lastLevel != client.level;
        if (worldChanged || ticksUntilScan-- <= 0) {
            lastLevel = client.level;
            ticksUntilScan = SCAN_INTERVAL_TICKS;
            int viewBlocks = Math.max(8, client.options.renderDistance().get() * 16 + 192);
            BlockPos playerPos = client.player.blockPosition();
            activeBeacons = BeaconScanner.findActiveBeacons(client.level, playerPos, viewBlocks);
        }

        updateUniformSnapshot(client.player.getEyePosition());
    }

    private static void updateUniformSnapshot(Vec3 camera) {
        float[] values = new float[MAX_BEACONS * 4];
        List<BeaconScanner.BeaconColumn> nearest = activeBeacons.stream()
                .sorted(Comparator.comparingDouble(beacon -> {
                    double dx = beacon.x() - camera.x;
                    double dz = beacon.z() - camera.z;
                    return dx * dx + dz * dz;
                }))
                .limit(MAX_BEACONS)
                .toList();

        int count = 0;
        for (BeaconScanner.BeaconColumn beacon : nearest) {
            int offset = count * 4;
            values[offset] = (float) (beacon.x() - camera.x);
            values[offset + 1] = (float) (beacon.y() - camera.y);
            values[offset + 2] = (float) (beacon.z() - camera.z);
            values[offset + 3] = 1.0f;
            count++;
        }

        uniformData = values;
        beaconCount = count;
    }

    /** Each vec4 stores beacon position relative to the current camera (xyz), plus an active marker. */
    public static float[] getUniformData() {
        return uniformData;
    }

    public static int getBeaconCount() {
        return beaconCount;
    }
}
