package dev.azzurone.beaconskybreak;

import net.minecraft.world.phys.Vec3;

/** Shared camera coordinates used by optional cloud-renderer integrations. */
public final class BeaconSkybreakState {
    private BeaconSkybreakState() {}

    public static volatile double cameraX;
    public static volatile double cameraZ;
    public static volatile double vanillaCloudY;

    public static void captureCamera(Vec3 camera, double cloudY) {
        cameraX = camera.x;
        cameraZ = camera.z;
        vanillaCloudY = cloudY;
    }
}
