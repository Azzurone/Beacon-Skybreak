package dev.azzurone.beaconskybreak.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.CloudRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Removes cloud mesh cells around active beacon beams. This is a render-only
 * change: it never edits blocks, chunks, or server data.
 */
@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin {
    private static final double CELL_SIZE = 12.0;
    private static final double BASE_RADIUS = 7.0;
    private static final double MAX_RADIUS = 25.0;
    private static final long CACHE_INTERVAL_MS = 500L;

    private static List<BeaconColumn> beaconSkybreak$columns = List.of();
    private static long beaconSkybreak$lastScan;
    private static Object beaconSkybreak$lastLevel;

    @Inject(method = "tryBuildCell", at = @At("HEAD"), cancellable = true, require = 1)
    private void beaconSkybreak$cutCloudCells(@Coerce Object relativePos, java.nio.ByteBuffer faceBuffer,
            int cellX, int cellZ, boolean extrude, int relativeCellX,
            int textureWidth, int relativeCellZ, int textureHeight, long[] cells,
            CallbackInfo ci) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.player == null) return;

        beaconSkybreak$refreshColumns(client);
        double viewY = client.player.getY();
        // CloudRenderer supplies absolute cloud-grid cell coordinates; each cell is 12 blocks wide.
        double cellCenterX = cellX * CELL_SIZE + CELL_SIZE * 0.5;
        double cellCenterZ = cellZ * CELL_SIZE + CELL_SIZE * 0.5;

        for (BeaconColumn column : beaconSkybreak$columns) {
            double dx = cellCenterX - column.x;
            double dz = cellCenterZ - column.z;
            double radius = Math.min(MAX_RADIUS, BASE_RADIUS + Math.max(0.0, viewY - column.y) * 0.035);
            if (dx * dx + dz * dz <= radius * radius) {
                ci.cancel();
                return;
            }
        }
    }

    private static void beaconSkybreak$refreshColumns(Minecraft client) {
        long now = System.currentTimeMillis();
        if (beaconSkybreak$lastLevel == client.level && now - beaconSkybreak$lastScan < CACHE_INTERVAL_MS) return;
        beaconSkybreak$lastLevel = client.level;
        beaconSkybreak$lastScan = now;

        List<BeaconColumn> found = new ArrayList<>();
        int view = Math.max(8, client.options.renderDistance().get() * 16);
        int minChunkX = Math.floorDiv(client.player.blockPosition().getX() - view, 16);
        int maxChunkX = Math.floorDiv(client.player.blockPosition().getX() + view, 16);
        int minChunkZ = Math.floorDiv(client.player.blockPosition().getZ() - view, 16);
        int maxChunkZ = Math.floorDiv(client.player.blockPosition().getZ() + view, 16);

        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                var chunk = client.level.getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null) continue;
                for (var blockEntity : chunk.getBlockEntities().values()) {
                    if (blockEntity instanceof BeaconBlockEntity beacon && !beacon.getBeamSections().isEmpty()) {
                        BlockPos pos = beacon.getBlockPos();
                        found.add(new BeaconColumn(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5));
                    }
                }
            }
        }
        beaconSkybreak$columns = List.copyOf(found);
    }

    private record BeaconColumn(double x, double y, double z) { }
}
