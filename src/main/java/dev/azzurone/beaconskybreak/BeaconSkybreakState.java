package dev.azzurone.beaconskybreak;

import java.util.List;

/** Thread-safe snapshot shared by Better Clouds' render and generation threads. */
public final class BeaconSkybreakState {
    private BeaconSkybreakState() {}

    public static volatile List<BeaconScanner.BeaconColumn> activeBeacons = List.of();
    public static volatile double cloudBaseY;

    public static void update(List<BeaconScanner.BeaconColumn> beacons, double cloudY) {
        activeBeacons = List.copyOf(beacons);
        cloudBaseY = cloudY;
    }
}
