package dev.azzurone.beaconskybreak.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin {
    private static final double CELL_SIZE = 12.0;
    private static final double BASE_RADIUS = 10.0;
    private static final double MAX_RADIUS = 20.0;
    private static final double DISTANCE_SCALE = 0.025;
    private static final long CACHE_INTERVAL_MS = 500L;
    private static final double CLOUD_SCROLL_PER_TICK = 0.030000001;

    private static List<BeaconColumn> beaconSkybreak$columns = List.of();
    private static List<BeaconColumn> beaconSkybreak$previousColumns;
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

    @Inject(method = "tryBuildCell", at = @At("HEAD"), cancellable = true, require = 1)
    private void beaconSkybreak$cutVanillaCloudCells(@Coerce Object relativePos,
            ByteBuffer faceBuffer, int centerCellX, int centerCellZ, boolean extrude,
            int relativeCellX, int textureWidth, int relativeCellZ,
            int textureHeight, long[] cells, CallbackInfo ci) {
        if (beaconSkybreak$columns.isEmpty()) return;

        // centerCellX/Z wrap texture lookup. Geometry itself is positioned by
        // relativeCellX/Z * 12 plus the camera-relative CloudInfo offset.
        double cellMinX = beaconSkybreak$cameraX + relativeCellX * CELL_SIZE
                - beaconSkybreak$xInCell;
        double cellMinZ = beaconSkybreak$cameraZ + relativeCellZ * CELL_SIZE
                - beaconSkybreak$zInCell;
        double cellMaxX = cellMinX + CELL_SIZE;
        double cellMaxZ = cellMinZ + CELL_SIZE;

        for (BeaconColumn column : beaconSkybreak$columns) {
            double nearestX = Math.max(cellMinX, Math.min(column.x, cellMaxX));
            double nearestZ = Math.max(cellMinZ, Math.min(column.z, cellMaxZ));
            double dx = column.x - nearestX;
            double dz = column.z - nearestZ;
            double radius = beaconSkybreak$radius(column.y, column.cloudY);
            if (dx * dx + dz * dz <= radius * radius) {
                ci.cancel();
                return;
            }
        }
    }

    private static double beaconSkybreak$radius(double beaconY, double cloudY) {
        double verticalDistance = Math.max(0.0, cloudY - beaconY);
        return Math.min(MAX_RADIUS, BASE_RADIUS + verticalDistance * DISTANCE_SCALE);
    }

    private static boolean beaconSkybreak$refreshColumns(Minecraft client, double cloudY) {
        long now = System.currentTimeMillis();
        if (beaconSkybreak$lastLevel == client.level
                && now - beaconSkybreak$lastScan < CACHE_INTERVAL_MS) {
            return false;
        }

        boolean levelChanged = beaconSkybreak$lastLevel != client.level;
        beaconSkybreak$lastLevel = client.level;
        beaconSkybreak$lastScan = now;

        List<BeaconColumn> found = new ArrayList<>();
        int view = Math.max(8, client.options.renderDistance().get() * 16);
        BlockPos playerPos = client.player.blockPosition();
        int minChunkX = Math.floorDiv(playerPos.getX() - view, 16);
        int maxChunkX = Math.floorDiv(playerPos.getX() + view, 16);
        int minChunkZ = Math.floorDiv(playerPos.getZ() - view, 16);
        int maxChunkZ = Math.floorDiv(playerPos.getZ() + view, 16);

        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                var chunk = client.level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null) continue;
                for (var blockEntity : chunk.getBlockEntities().values()) {
                    if (blockEntity instanceof BeaconBlockEntity beacon
                            && !beacon.getBeamSections().isEmpty()) {
                        BlockPos pos = beacon.getBlockPos();
                        found.add(new BeaconColumn(
                                pos.getX() + 0.5, pos.getZ() + 0.5, pos.getY(), cloudY));
                    }
                }
            }
        }

        List<BeaconColumn> updated = List.copyOf(found);
        boolean changed = levelChanged || !updated.equals(beaconSkybreak$previousColumns);
        beaconSkybreak$columns = updated;
        beaconSkybreak$previousColumns = updated;
        return changed;
    }

    private record BeaconColumn(double x, double z, double y, double cloudY) { }
}
