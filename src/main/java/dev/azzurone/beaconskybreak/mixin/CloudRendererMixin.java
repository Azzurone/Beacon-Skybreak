package dev.azzurone.beaconskybreak.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.core.BlockPos;
import dev.azzurone.beaconskybreak.BeaconScanner;
import dev.azzurone.beaconskybreak.BeaconSkybreakState;
import dev.azzurone.beaconskybreak.render.SkybreakCloudMesh;
import dev.azzurone.beaconskybreak.render.SkybreakCloudRenderer;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin {
    private static final long CACHE_INTERVAL_MS = 500L;

    private static List<BeaconScanner.BeaconColumn> beaconSkybreak$columns = List.of();
    private static List<BeaconScanner.BeaconColumn> beaconSkybreak$previousColumns;
    private static long beaconSkybreak$lastScan;
    private static Object beaconSkybreak$lastLevel;

    @Shadow
    public abstract void markForRebuild();

    @Inject(method = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V",
            at = @At("HEAD"), require = 1)
    private void beaconSkybreak$captureCloudGrid(int color, @Coerce Object cloudStatus,
            float bottomY, int range, Vec3 cameraPosition, long gameTime, float partialTicks,
            CallbackInfo ci) {
        BeaconSkybreakState.captureCamera(cameraPosition, bottomY);
    }

    @Inject(method = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V",
            at = @At("TAIL"), require = 1)
    private void beaconSkybreak$refreshBeforeCloudBuild(int color, @Coerce Object cloudStatus,
            float bottomY, int range, Vec3 cameraPosition, long gameTime, float partialTicks,
            CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.player == null) {
            beaconSkybreak$lastLevel = null;
            beaconSkybreak$previousColumns = null;
            beaconSkybreak$columns = List.of();
            SkybreakCloudRenderer.prepare(new float[0], cameraPosition);
            return;
        }

        if (beaconSkybreak$refreshColumns(client)) {
            markForRebuild();
        }

        double animationTime = gameTime + partialTicks;
        float[] mesh = SkybreakCloudMesh.build(color, cameraPosition.x, cameraPosition.z, bottomY,
                beaconSkybreak$columns, animationTime);
        SkybreakCloudRenderer.prepare(mesh, cameraPosition);
    }

    @Inject(method = "render(Lnet/minecraft/client/CloudStatus;Lcom/mojang/renderpearl/api/commands/RenderPass;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void beaconSkybreak$renderReplacementClouds(@Coerce Object cloudStatus, RenderPass pass,
            CallbackInfo ci) {
        if (beaconSkybreak$columns.isEmpty()) return;
        SkybreakCloudRenderer.render(pass);
        ci.cancel();
    }

    private static boolean beaconSkybreak$refreshColumns(Minecraft client) {
        long now = System.currentTimeMillis();
        if (beaconSkybreak$lastLevel == client.level
                && now - beaconSkybreak$lastScan < CACHE_INTERVAL_MS) {
            return false;
        }

        boolean levelChanged = beaconSkybreak$lastLevel != client.level;
        beaconSkybreak$lastLevel = client.level;
        beaconSkybreak$lastScan = now;

        int view = Math.max(8, client.options.renderDistance().get() * 16);
        BlockPos playerPos = client.player.blockPosition();
        List<BeaconScanner.BeaconColumn> found =
                BeaconScanner.findActiveBeacons(client.level, playerPos, view);

        List<BeaconScanner.BeaconColumn> updated = List.copyOf(found);
        boolean changed = levelChanged || !updated.equals(beaconSkybreak$previousColumns);
        beaconSkybreak$columns = updated;
        beaconSkybreak$previousColumns = updated;
        return changed;
    }
}