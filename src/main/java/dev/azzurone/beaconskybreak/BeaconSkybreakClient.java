package dev.azzurone.beaconskybreak;

import net.fabricmc.api.ClientModInitializer;

public final class BeaconSkybreakClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // The cloud cutout is applied directly during vanilla CloudRenderer mesh extraction.
    }
}
