package dev.azzurone.beaconskybreak.mixin.iris;

import com.google.common.collect.ImmutableList;
import dev.azzurone.beaconskybreak.BeaconSkybreakShaderPatch;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Path;
import java.util.Map;
import java.util.function.Function;

/** Applies the BSL-specific patch to expanded shader sources before Iris compiles them. */
@Mixin(targets = "net.irisshaders.iris.shaderpack.ShaderPack")
public abstract class ShaderPackMixin {
    @Shadow @Final @Mutable
    private Function<Object, String> sourceProvider;

    @Inject(
            method = "<init>(Ljava/nio/file/Path;Ljava/util/Map;Lcom/google/common/collect/ImmutableList;Z)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/irisshaders/iris/shaderpack/programs/ProgramSet;<init>(Lnet/irisshaders/iris/shaderpack/include/AbsolutePackPath;Ljava/util/function/Function;Lnet/irisshaders/iris/shaderpack/properties/ShaderProperties;Lnet/irisshaders/iris/shaderpack/ShaderPack;)V",
                    shift = At.Shift.BEFORE,
                    ordinal = 0
            ),
            require = 1
    )
    private void beaconSkybreak$wrapShaderSources(
            Path root,
            Map<String, String> changedConfigs,
            ImmutableList<?> environmentDefines,
            boolean isZip,
            CallbackInfo ci
    ) {
        Function<Object, String> original = this.sourceProvider;
        this.sourceProvider = path -> BeaconSkybreakShaderPatch.patch(original.apply(path));
    }
}
