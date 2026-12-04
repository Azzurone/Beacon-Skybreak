package dev.azzurone.beaconskybreak.mixin;

import dev.azzurone.beaconskybreak.render.SkybreakCloudRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
    @Inject(method = "render", at = @At("RETURN"))
    private void beaconSkybreak$finishCloudFrame(CallbackInfo ci) {
        SkybreakCloudRenderer.endFrame();
    }
}
