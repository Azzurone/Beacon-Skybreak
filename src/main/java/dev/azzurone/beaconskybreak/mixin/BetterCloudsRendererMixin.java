package dev.azzurone.beaconskybreak.mixin;

import dev.azzurone.beaconskybreak.BeaconScanner;
import dev.azzurone.beaconskybreak.BeaconSkybreakState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.client.renderer.fog.FogData;

@Mixin(targets = "com.qendolin.betterclouds.rendering.blaze3d.Blaze3DRenderer")
public abstract class BetterCloudsRendererMixin {
    @Shadow @Final protected Minecraft client;
    @Shadow protected float cloudHeight;

    @Inject(
        method = "prepare(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;JJFLorg/joml/Vector3d;Lnet/minecraft/client/renderer/fog/FogData;)Lcom/qendolin/betterclouds/rendering/PrepareResult;",
        at = @At("HEAD"),
        require = 1
    )
    private void beaconSkybreak$updateBeaconColumns(
            Matrix4f view, Matrix4f projection, long cloudTicks, long clientTicks,
            float tickDelta, Vector3d camera, FogData fogData,
            CallbackInfoReturnable<?> cir) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            BeaconSkybreakState.update(java.util.List.of(), cloudHeight);
            return;
        }
        int viewBlocks = Math.max(128, minecraft.options.renderDistance().get() * 16);
        BlockPos center = BlockPos.containing(camera.x, camera.y, camera.z);
        var columns = BeaconScanner.findActiveBeacons(minecraft.level, center, viewBlocks);
        BeaconSkybreakState.update(columns, cloudHeight);
    }
}
