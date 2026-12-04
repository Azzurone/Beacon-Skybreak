package dev.azzurone.beaconskybreak.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.core.BlockPos;
import dev.azzurone.beaconskybreak.BeaconScanner;
import dev.azzurone.beaconskybreak.BeaconSkybreakState;
import net.fabricmc.loader.api.FabricLoader;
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
    private static final double CELL_SIZE = 12.0;
    private static final double BASE_RADIUS = 10.0;
    private static final double MAX_RADIUS = 20.0;
    private static final double DISTANCE_SCALE = 0.025;
    private static final long CACHE_INTERVAL_MS = 500L;
    private static final double CLOUD_SCROLL_PER_TICK = 0.030000001;

    private static List<BeaconScanner.BeaconColumn> beaconSkybreak$columns = List.of();
    private static List<BeaconScanner.BeaconColumn> beaconSkybreak$previousColumns;
    private static long beaconSkybreak$lastScan;
    private static Object beaconSkybreak$lastLevel;

    // Mirrors the camera-relative origin written into vanilla's CloudInfo UBO.
    private static double beaconSkybreak$cameraX;
    private static double beaconSkybreak$cameraZ;
    private static double beaconSkybreak$xInCell;
    private static double beaconSkybreak$zInCell;

    @Shadow
    public abstract void markForRebuild();

    @Inject(method = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V", at = @At("HEAD"), require = 1)
    private void beaconSkybreak$captureCloudGrid(int color, @Coerce Object cloudStatus,
            float bottomY, int range, Vec3 cameraPosition, long gameTime, float partialTicks,
            CallbackInfo ci) {
        BeaconSkybreakState.captureCamera(cameraPosition, bottomY);
        beaconSkybreak$cameraX = cameraPosition.x;
        beaconSkybreak$cameraZ = cameraPosition.z;

        // Vanilla's scroll period is textureWidth * 400 ticks. Modulo 400
        // preserves the position within a 12-block cell for any texture width.
        double cloudScroll = ((gameTime % 400L) + partialTicks) * CLOUD_SCROLL_PER_TICK;
        double cloudX = cameraPosition.x + cloudScroll;
        double cloudZ = cameraPosition.z + 3.9600000381469727;

        beaconSkybreak$xInCell = cloudX - Math.floor(cloudX / CELL_SIZE) * CELL_SIZE;
        beaconSkybreak$zInCell = cloudZ - Math.floor(cloudZ / CELL_SIZE) * CELL_SIZE;
    }

    @Inject(method = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V", at = @At("TAIL"), require = 1)
    private void beaconSkybreak$refreshBeforeCloudBuild(int color, @Coerce Object cloudStatus,
            float bottomY, int range, Vec3 cameraPosition, long gameTime, float partialTicks,
            CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.player == null) {
            beaconSkybreak$lastLevel = null;
            beaconSkybreak$previousColumns = null;
            beaconSkybreak$columns = List.of();
            return;
        }
        if (beaconSkybreak$refreshColumns(client, bottomY)) {
            markForRebuild();
        }
    }

    @Inject(method = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V", at = @At("TAIL"), require = 1)
    private void beaconSkybreak$prepareCustomClouds(int color, @Coerce Object cloudStatus,
            float bottomY, int range, Vec3 cameraPosition, long gameTime, float partialTicks,
            CallbackInfo ci) {
        if (FabricLoader.getInstance().isModLoaded("betterclouds")) {
            SkybreakCloudRenderer.prepare(new float[0], cameraPosition);
            return;
        }
        if (beaconSkybreak$columns.isEmpty()) {
            SkybreakCloudRenderer.prepare(new float[0], cameraPosition);
            return;
        }
        float[] mesh = SkybreakCloudMesh.build(cameraPosition.x, cameraPosition.z, bottomY,
                beaconSkybreak$columns);
        SkybreakCloudRenderer.prepare(mesh, cameraPosition);
    }

    @Inject(method = "render(Lnet/minecraft/client/CloudStatus;Lcom/mojang/renderpearl/api/commands/RenderPass;)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void beaconSkybreak$renderReplacementClouds(@Coerce Object cloudStatus, RenderPass pass,
            CallbackInfo ci) {
        if (FabricLoader.getInstance().isModLoaded("betterclouds")) return;
        if (beaconSkybreak$columns.isEmpty()) return;
        SkybreakCloudRenderer.render(pass);
        ci.cancel();
    }

    private static double beaconSkybreak$radius(double beaconY, double cloudY) {
        double verticalDistance = Math.max(0.0, cloudY - beaconY);
        return Math.min(MAX_RADIUS, BASE_RADIUS + verticalDistance * DISTANCE_SCALE);
    }

    private static double beaconSkybreak$cloudY;

    private static boolean beaconSkybreak$refreshColumns(Minecraft client, double cloudY) {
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
        beaconSkybreak$cloudY = cloudY;

        List<BeaconScanner.BeaconColumn> updated = List.copyOf(found);
        boolean changed = levelChanged || !updated.equals(beaconSkybreak$previousColumns);
        beaconSkybreak$columns = updated;
        beaconSkybreak$previousColumns = updated;
        return changed;
    }
}
