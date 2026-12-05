package dev.azzurone.beaconskybreak;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** Registers Beacon Skybreak's dynamic values with Iris without bundling Iris classes. */
public final class IrisUniformRegistrar {
    private static final Logger LOGGER = LoggerFactory.getLogger("Beacon Skybreak");
    private static volatile boolean loggedFailure;

    private IrisUniformRegistrar() {}

    @SuppressWarnings("unchecked")
    public static void register(Object uniformHolder) {
        try {
            ClassLoader loader = uniformHolder.getClass().getClassLoader();
            Class<?> notifierType = Class.forName(
                    "net.irisshaders.iris.gl.state.ValueUpdateNotifier", true, loader);

            Object notifier = Proxy.newProxyInstance(loader, new Class<?>[]{notifierType},
                    (proxy, method, args) -> null);

            Method arrayMethod = uniformHolder.getClass().getMethod(
                    "uniform4fArray", String.class, Supplier.class, notifierType);
            Method countMethod = uniformHolder.getClass().getMethod(
                    "uniform1i", String.class, IntSupplier.class, notifierType);

            arrayMethod.invoke(uniformHolder,
                    "skybreakBeaconData",
                    (Supplier<float[]>) BeaconSkybreakData::getUniformData,
                    notifier);
            countMethod.invoke(uniformHolder,
                    "skybreakBeaconCount",
                    (IntSupplier) BeaconSkybreakData::getBeaconCount,
                    notifier);
        } catch (ReflectiveOperationException | LinkageError exception) {
            if (!loggedFailure) {
                loggedFailure = true;
                LOGGER.error("Could not register Beacon Skybreak uniforms with this Iris build.", exception);
            }
        }
    }
}
