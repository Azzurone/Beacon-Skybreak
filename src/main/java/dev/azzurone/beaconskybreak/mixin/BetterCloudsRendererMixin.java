package dev.azzurone.beaconskybreak.mixin;

import dev.azzurone.beaconskybreak.BeaconScanner;
import dev.azzurone.beaconskybreak.BeaconSkybreakState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.qendolin.betterclouds.rendering.CloudRenderer")
public abstract class BetterCloudsRendererMixin {
    @Inject(
        method = "updateGenerator(Lorg/joml/Vector3d;JJF)V",
        at = @At("HEAD"),
        require = 1
    )
    private void beaconSkybreak$refreshBeaconCutouts(
            Vector3d camera, long cloudTicks, long clientTicks, float tickDelta,
            CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            if (BeaconSkybreakState.update(java.util.List.of(), 0.0)) {
                ((CloudRendererAccessor) this).beaconSkybreak$getGenerator().clear();
            }
            return;
        }

        if (!BeaconSkybreakState.shouldScan(minecraft.level.getGameTime())) return;

        double cloudBase = ((CloudRendererAccessor) this).beaconSkybreak$getCloudHeight();
        int viewBlocks = Math.max(128, minecraft.options.renderDistance().get() * 16);
        BlockPos center = BlockPos.containing(camera.x, camera.y, camera.z);
        var columns = BeaconScanner.findActiveBeacons(minecraft.level, center, viewBlocks);

        // Clear stale generated geometry so the next Better Clouds task uses the new beacon snapshot.
        if (BeaconSkybreakState.update(columns, cloudBase)) {
            ((CloudRendererAccessor) this).beaconSkybreak$getGenerator().clear();
        }
    }
}
