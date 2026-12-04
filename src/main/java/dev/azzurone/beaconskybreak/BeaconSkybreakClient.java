package dev.azzurone.beaconskybreak;

import dev.azzurone.beaconskybreak.render.SkybreakCloudRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;

public final class BeaconSkybreakClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> SkybreakCloudRenderer.close());
    }
}
