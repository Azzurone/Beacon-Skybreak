package dev.azzurone.beaconskybreak.mixin;

import dev.azzurone.beaconskybreak.BeaconScanner;
import dev.azzurone.beaconskybreak.BeaconSkybreakState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Optional integration with Better Clouds.
 *
 * Better Clouds animates its own cloud instances in a time-driven shader.
 * We preserve that renderer and move instances inside active beacon columns
 * out of the clip volume, leaving a real opening in the animated cloud field.
 */
@Pseudo
@Mixin(targets = "com.qendolin.betterclouds.rendering.blaze3d.Blaze3DRenderer", remap = false)
public abstract class BetterCloudsRendererMixin {
    private static final float HIDDEN_POINT_Y = -1_000_000.0f;
    private static final double BASE_HOLE_RADIUS = 80.0;
    private static final double RADIUS_PER_VERTICAL_BLOCK = 0.18;
    private static final double MAX_HOLE_RADIUS = 192.0;
    private static final long SCAN_INTERVAL_MS = 400L;

    private static Object beaconSkybreak$lastLevel;
    private static long beaconSkybreak$lastScan;
    private static List<BeaconScanner.BeaconColumn> beaconSkybreak$beacons = List.of();

    @Redirect(
            method = "lambda$uploadPointsToBuffer$0",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/qendolin/betterclouds/generator/ChunkedGenerator$Point;y()F",
                    remap = false
            ),
            require = 1,
            remap = false
    )
    private float beaconSkybreak$maskCloudInstances(@Coerce Object point) {
        float originalY = beaconSkybreak$readFloat(point, "y");
        try {
            Minecraft client = Minecraft.getInstance();
            if (client.level == null || client.player == null) return originalY;

            List<BeaconScanner.BeaconColumn> beacons = beaconSkybreak$activeBeacons(client);
            if (beacons.isEmpty()) return originalY;

            Object generator = beaconSkybreak$readField(this, "generator");
            double cameraX = BeaconSkybreakState.cameraX;
            double cameraZ = BeaconSkybreakState.cameraZ;
            if (cameraX == 0.0 && cameraZ == 0.0) {
                cameraX = client.player.getX();
                cameraZ = client.player.getZ();
            }

            double originX = beaconSkybreak$invokeDouble(generator, "renderOriginX", cameraX);
            double originZ = beaconSkybreak$invokeDouble(generator, "renderOriginZ", cameraZ);
            double worldX = beaconSkybreak$readFloat(point, "x") + originX + cameraX;
            double worldZ = beaconSkybreak$readFloat(point, "z") + originZ + cameraZ;
            double cloudY = beaconSkybreak$invokeNoArgDouble(this, "getCloudHeight");

            for (BeaconScanner.BeaconColumn beacon : beacons) {
                double verticalDistance = Math.max(0.0, cloudY - beacon.y());
                double radius = Math.min(MAX_HOLE_RADIUS,
                        BASE_HOLE_RADIUS + verticalDistance * RADIUS_PER_VERTICAL_BLOCK);
                double dx = worldX - beacon.x();
                double dz = worldZ - beacon.z();
                if (dx * dx + dz * dz <= radius * radius) {
                    return HIDDEN_POINT_Y;
                }
            }
        } catch (Throwable ignored) {
            // Keep the original cloud point if Better Clouds changes its internals.
        }
        return originalY;
    }

    private static List<BeaconScanner.BeaconColumn> beaconSkybreak$activeBeacons(Minecraft client) {
        long now = System.currentTimeMillis();
        if (beaconSkybreak$lastLevel != client.level
                || now - beaconSkybreak$lastScan >= SCAN_INTERVAL_MS) {
            beaconSkybreak$lastLevel = client.level;
            beaconSkybreak$lastScan = now;
            int viewBlocks = Math.max(16, client.options.renderDistance().get() * 16);
            beaconSkybreak$beacons = BeaconScanner.findActiveBeacons(
                    client.level, client.player.blockPosition(), viewBlocks);
        }
        return beaconSkybreak$beacons;
    }

    private static float beaconSkybreak$readFloat(Object target, String name) {
        try {
            return ((Number) target.getClass().getMethod(name).invoke(target)).floatValue();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static double beaconSkybreak$invokeNoArgDouble(Object target, String name) {
        try {
            return ((Number) target.getClass().getMethod(name).invoke(target)).doubleValue();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static double beaconSkybreak$invokeDouble(Object target, String name, double argument) {
        try {
            Method method = target.getClass().getMethod(name, double.class);
            return ((Number) method.invoke(target, argument)).doubleValue();
        } catch (ReflectiveOperationException e) {
            if ("getCloudHeight".equals(name)) {
                try {
                    return ((Number) target.getClass().getMethod(name).invoke(target)).doubleValue();
                } catch (ReflectiveOperationException nested) {
                    throw new IllegalStateException(nested);
                }
            }
            throw new IllegalStateException(e);
        }
    }

    private static Object beaconSkybreak$readField(Object target, String name) {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(target);
            } catch (NoSuchFieldException ignored) {
                // Search the parent class where Better Clouds declares its generator.
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("Better Clouds generator field not found");
    }
}
