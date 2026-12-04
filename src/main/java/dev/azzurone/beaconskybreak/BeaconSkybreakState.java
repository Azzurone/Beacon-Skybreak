package dev.azzurone.beaconskybreak;

import java.util.List;

/** Thread-safe snapshot shared by Better Clouds' render and generation threads. */
public final class BeaconSkybreakState {
    private BeaconSkybreakState() {}

    public static volatile List<BeaconScanner.BeaconColumn> activeBeacons = List.of();
    public static volatile double cloudBaseY;
    private static long lastScanTick = Long.MIN_VALUE;

    public static synchronized boolean shouldScan(long gameTime) {
        if (lastScanTick != Long.MIN_VALUE && gameTime >= lastScanTick
                && gameTime - lastScanTick < 10) {
            return false;
        }
        lastScanTick = gameTime;
        return true;
    }

    /** Returns true only when the active beacon set changed. */
    public static boolean update(List<BeaconScanner.BeaconColumn> beacons, double cloudY) {
        List<BeaconScanner.BeaconColumn> snapshot = List.copyOf(beacons);
        boolean changed = !activeBeacons.equals(snapshot);
        activeBeacons = snapshot;
        cloudBaseY = cloudY;
        return changed;
    }
}
