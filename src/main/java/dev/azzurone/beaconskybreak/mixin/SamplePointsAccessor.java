package dev.azzurone.beaconskybreak.mixin;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(targets = "com.qendolin.betterclouds.generator.ChunkedGenerator$SamplePoints")
public interface SamplePointsAccessor {
    @Invoker("points")
    ObjectArrayList<AABB> beaconSkybreak$points();
}
