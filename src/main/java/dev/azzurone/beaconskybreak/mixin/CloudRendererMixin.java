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

/**
 * Alters the vanilla cloud mesh while CloudRenderer builds it.
 * Only client-side cloud geometry is affected; world blocks and server data
 * are never changed.
 */
@Mixin(CloudRenderer.class)
public abstract class CloudRendererMixin {
    private static final double CELL_SIZE = 12.0;
    private static final double BASE_RADIUS = 10.0;
    private static final double MAX_RADIUS = 20.0;
    private static final double DISTANCE_SCALE = 0.025;
    private static final long CACHE_INTERVAL_MS = 500L;

    private static List<BeaconColumn> beaconSkybreak$columns = List.of();
    private static List<BeaconColumn> beaconSkybreak$previousColumns;
    private static long beaconSkybreak$lastScan;
    private static Object beaconSkybreak$lastLevel;

    @Shadow
    public abstract void markForRebuild();

    /**
     * Cloud meshes are cached by vanilla. Refresh beacon data after the normal
     * prepare pass and request a rebuild only when the set of active beams changes.
     */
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

    /**
     * This hook runs while vanilla is generating its real cloud mesh.
     * Remove only cloud cells whose 12x12 footprint intersects the beam opening.
     */
    @Inject(method = "tryBuildCell", at = @At("HEAD"), cancellable = true, require = 1)
    private void beaconSkybreak$cutVanillaCloudCells(@Coerce Object relativePos,
            ByteBuffer faceBuffer, int cellX, int cellZ, boolean extrude,
            int relativeCellX, int textureWidth, int relativeCellZ,
            int textureHeight, long[] cells, CallbackInfo ci) {
        if (beaconSkybreak$columns.isEmpty()) return;

        // cellX/cellZ are the camera-centred world cell coordinates.
        // relativeCellX/Z are texture-array indices, so centre them around that origin.
        double worldCellX = cellX + relativeCellX - textureWidth / 2.0;
        double worldCellZ = cellZ + relativeCellZ - textureHeight / 2.0;
        double cellMinX = worldCellX * CELL_SIZE;
        double cellMaxX = cellMinX + CELL_SIZE;
        double cellMinZ = worldCellZ * CELL_SIZE;
        double cellMaxZ = cellMinZ + CELL_SIZE;

        for (BeaconColumn column : beaconSkybreak$columns) {
            double dx = column.x - Math.max(cellMinX, Math.min(column.x, cellMaxX));
            double dz = column.z - Math.max(cellMinZ, Math.min(column.z, cellMaxZ));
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

    /**
     * @return true if the active-beacon list changed and the vanilla mesh is stale.
     */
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
