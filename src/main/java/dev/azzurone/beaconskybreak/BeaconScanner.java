package dev.azzurone.beaconskybreak;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds loaded, fully constructed beacons with an active beam.
 *
 * The pyramid validation mirrors Beacon Freedom's BeaconRangeChecker,
 * rather than assuming that the presence of a beacon block entity means
 * the beacon is operational.
 */
public final class BeaconScanner {
    private BeaconScanner() {}

    public static List<BeaconColumn> findActiveBeacons(Level level, BlockPos center, int viewBlocks) {
        List<BeaconColumn> found = new ArrayList<>();

        int minChunkX = Math.floorDiv(center.getX() - viewBlocks, 16);
        int maxChunkX = Math.floorDiv(center.getX() + viewBlocks, 16);
        int minChunkZ = Math.floorDiv(center.getZ() - viewBlocks, 16);
        int maxChunkZ = Math.floorDiv(center.getZ() + viewBlocks, 16);

        for (int chunkX = minChunkX; chunkX <= maxChunkX; chunkX++) {
            for (int chunkZ = minChunkZ; chunkZ <= maxChunkZ; chunkZ++) {
                if (!level.hasChunk(chunkX, chunkZ)) continue;
                LevelChunk chunk = level.getChunk(chunkX, chunkZ);

                for (var blockEntity : chunk.getBlockEntities().values()) {
                    if (!(blockEntity instanceof BeaconBlockEntity beacon)) continue;
                    if (beacon.getBeamSections().isEmpty()) continue;

                    BlockPos pos = beacon.getBlockPos();
                    int levels = getPyramidLevels(level, pos);
                    if (levels <= 0) continue;

                    found.add(new BeaconColumn(
                            pos.getX() + 0.5,
                            pos.getZ() + 0.5,
                            pos.getY(),
                            levels
                    ));
                }
            }
        }

        return List.copyOf(found);
    }

    private static int getPyramidLevels(Level level, BlockPos beaconPos) {
        int completeLevels = 0;

        for (int layer = 1; layer <= 4; layer++) {
            int y = beaconPos.getY() - layer;
            boolean complete = true;

            for (int dx = -layer; dx <= layer && complete; dx++) {
                for (int dz = -layer; dz <= layer; dz++) {
                    BlockPos basePos = new BlockPos(
                            beaconPos.getX() + dx,
                            y,
                            beaconPos.getZ() + dz
                    );
                    if (!level.getBlockState(basePos).is(BlockTags.BEACON_BASE_BLOCKS)) {
                        complete = false;
                        break;
                    }
                }
            }

            if (!complete) break;
            completeLevels = layer;
        }

        return completeLevels;
    }

    public record BeaconColumn(double x, double z, int y, int pyramidLevels) {}
}
