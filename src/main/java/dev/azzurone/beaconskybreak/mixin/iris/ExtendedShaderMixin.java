package dev.azzurone.beaconskybreak.mixin.iris;

import dev.azzurone.beaconskybreak.IrisUniformRegistrar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.function.Consumer;

/** Adds Beacon Skybreak's uniforms to Iris shader programs as they are created. */
@Mixin(targets = "net.irisshaders.iris.pipeline.programs.ExtendedShader")
public abstract class ExtendedShaderMixin {
    @SuppressWarnings("unchecked")
    @Redirect(
            method = "<init>",
            at = @At(
                    value = "INVOKE",
                    target = "Ljava/util/function/Consumer;accept(Ljava/lang/Object;)V"
            ),
            require = 1
    )
    private void beaconSkybreak$registerUniforms(Consumer<?> uniformCreator, Object uniformBuilder) {
        ((Consumer<Object>) uniformCreator).accept(uniformBuilder);
        IrisUniformRegistrar.register(uniformBuilder);
    }
}
