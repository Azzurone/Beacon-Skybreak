package dev.azzurone.beaconskybreak.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "com.qendolin.betterclouds.rendering.CloudRenderer")
public interface CloudRendererAccessor {
    @Accessor("cloudHeight")
    float beaconSkybreak$getCloudHeight();
}
