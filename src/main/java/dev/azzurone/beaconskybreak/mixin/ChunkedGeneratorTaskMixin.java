package dev.azzurone.beaconskybreak.mixin;

import dev.azzurone.beaconskybreak.BeaconScanner;
import dev.azzurone.beaconskybreak.BeaconSkybreakState;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.Coerce;
import java.util.List;

@Mixin(targets = "com.qendolin.betterclouds.generator.ChunkedGenerator$Task")
public abstract class ChunkedGeneratorTaskMixin {
    private static final double BASE_RADIUS = 80.0;
    private static final double MAX_RADIUS = 192.0;
    private static final double RADIUS_PER_BLOCK = 0.18;

    @Redirect(
        method = "run",
        at = @At(
            value = "INVOKE",
            target = "Lcom/qendolin/betterclouds/generator/ChunkedGenerator$SamplePoints;points()Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"
        ),
        // Better Clouds 1.15.1+26.3 invokes SamplePoints.points() exactly once in Task.run().
        require = 1
    )
    private ObjectArrayList<AABB> beaconSkybreak$filterCloudPoints(@Coerce Object samplePoints) {
        ObjectArrayList<AABB> original = ((SamplePointsAccessor) samplePoints).beaconSkybreak$points();
        List<BeaconScanner.BeaconColumn> beacons = BeaconSkybreakState.activeBeacons;
        if (beacons.isEmpty() || original.isEmpty()) return original;

        ObjectArrayList<AABB> filtered = new ObjectArrayList<>(original.size());
        double cloudBase = BeaconSkybreakState.cloudBaseY;
        for (AABB point : original) {
            double worldY = cloudBase + point.minY;
            boolean insideOpening = false;
            for (BeaconScanner.BeaconColumn beacon : beacons) {
                double dx = point.minX - beacon.x();
                double dz = point.minZ - beacon.z();
                double verticalDistance = Math.max(0.0, worldY - beacon.y());
                double radius = Math.min(MAX_RADIUS, BASE_RADIUS + verticalDistance * RADIUS_PER_BLOCK);
                if (dx * dx + dz * dz < radius * radius) {
                    insideOpening = true;
                    break;
                }
            }
            if (!insideOpening) filtered.add(point);
        }
        return filtered;
    }
}
