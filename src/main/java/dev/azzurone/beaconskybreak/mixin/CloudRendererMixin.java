package dev.azzurone.beaconskybreak.mixin;

import dev.azzurone.beaconskybreak.BeaconScanner;
import dev.azzurone.beaconskybreak.BeaconSkybreakState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteBuffer;
import java.util.List;

/**
 * Removes vanilla cloud cells inside active beacon openings.
 *
 * Because the cells are removed before vanilla uploads its cloud mesh, the
 * normal cloud shader, lighting, animation, fog, and render path stay intact.
 */
@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin {
    private static final long CACHE_INTERVAL_MS = 500L;
    private static final double VANILLA_CLOUD_CELL_SIZE = 12.0;
    private static final double BASE_HOLE_RADIUS = 80.0;
    private static final double MAX_HOLE_RADIUS = 192.0;
    private static final double RADIUS_PER_BLOCK = 0.18;
    private static final double CELL_HALF_DIAGONAL = 8.49;

    private static List<BeaconScanner.BeaconColumn> beaconSkybreak$columns = List.of();
    private static List<BeaconScanner.BeaconColumn> beaconSkybreak$previousColumns;
    private static long beaconSkybreak$lastScan;
    private static Object beaconSkybreak$lastLevel;

    private static double beaconSkybreak$cameraX;
    private static double beaconSkybreak$cameraZ;
    private static double beaconSkybreak$cloudBottomY;
    private static double beaconSkybreak$xInCell;
    private static double beaconSkybreak$zInCell;

    @Shadow
    public abstract void markForRebuild();

    @Inject(method = "prepare(ILnet/minecraft/client/CloudStatus;FILnet/minecraft/world/phys/Vec3;JF)V",
            at = @At("HEAD"), require = 1)
    private void beaconSkybreak$captureCloudGrid(int color, @Coerce Object cloudStatus,
            float bottomY, int range, Vec3 cameraPosition, long gameTime, float partialTicks,
            CallbackInfo ci) {
        BeaconSkybreakState.captureCamera(cameraPosition, bottomY);

        beaconSkybreak$cameraX = cameraPosition.x;
        beaconSkybreak$cameraZ = cameraPosition.z;
        beaconSkybreak$cloudBottomY = bottomY;

        // Vanilla shifts its tiled cloud grid by 0.03 blocks per tick and 3.96 blocks on Z.
        // Only the offset modulo one 12-block cell is needed to locate each world-space cell.
        double cloudDrift = (gameTime + partialTicks) * 0.03;
        beaconSkybreak$xInCell = positiveModulo(cameraPosition.x + cloudDrift, VANILLA_CLOUD_CELL_SIZE);
        beaconSkybreak$zInCell = positiveModulo(cameraPosition.z + 3.96, VANILLA_CLOUD_CELL_SIZE);

        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.player == null) {
            beaconSkybreak$lastLevel = null;
            beaconSkybreak$previousColumns = null;
            beaconSkybreak$columns = List.of();
            return;
        }

        if (beaconSkybreak$refreshColumns(client)) {
            markForRebuild();
        }
    }

    @Inject(
            method = "tryBuildCell(Lnet/minecraft/client/renderer/CloudRenderer$RelativeCameraPos;Ljava/nio/ByteBuffer;IIZIIII[J)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void beaconSkybreak$cutOutBeaconCells(@Coerce Object relativeCameraPos,
            ByteBuffer faceBuffer, int centerCellX, int centerCellZ, boolean extrude,
            int relativeCellX, int textureWidth, int relativeCellZ, int textureHeight,
            long[] cells, CallbackInfo ci) {
        if (beaconSkybreak$columns.isEmpty()) return;

        double cellCenterX = beaconSkybreak$cameraX
                + relativeCellX * VANILLA_CLOUD_CELL_SIZE
                - beaconSkybreak$xInCell + VANILLA_CLOUD_CELL_SIZE * 0.5;
        double cellCenterZ = beaconSkybreak$cameraZ
                + relativeCellZ * VANILLA_CLOUD_CELL_SIZE
                - beaconSkybreak$zInCell + VANILLA_CLOUD_CELL_SIZE * 0.5;

        if (insideAnyBeaconOpening(cellCenterX, cellCenterZ)) {
            ci.cancel();
        }
    }

    private static boolean insideAnyBeaconOpening(double x, double z) {
        for (BeaconScanner.BeaconColumn beacon : beaconSkybreak$columns) {
            double dx = x - beacon.x();
            double dz = z - beacon.z();
            double verticalDistance = Math.max(0.0, beaconSkybreak$cloudBottomY - beacon.y());
            double radius = Math.min(MAX_HOLE_RADIUS,
                    BASE_HOLE_RADIUS + verticalDistance * RADIUS_PER_BLOCK);
            double effectiveRadius = radius + CELL_HALF_DIAGONAL;
            if (dx * dx + dz * dz < effectiveRadius * effectiveRadius) {
                return true;
            }
        }
        return false;
    }

    private static double positiveModulo(double value, double modulus) {
        return value - Math.floor(value / modulus) * modulus;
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
