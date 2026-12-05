# Beacon Skybreak

A client-side Fabric mod for Minecraft 26.3 that creates a broad opening through BSL's shader-rendered clouds above active beacons.

## Current target

- Minecraft 26.3
- Fabric Loader 0.19.5+
- Java 25
- Iris 1.11.7
- BSL Shaders 10.1.8

This first shader-only implementation is intentionally targeted at the supplied BSL version. It does not use vanilla cloud geometry, Better Clouds, or YACL.

## Cloud opening

- Detects loaded active beacons and validates their beacon pyramids.
- Applies the cutout to BSL's volumetric cloud samples and its skybox cloud samples.
- Starts at an 80-block radius.
- Adds 0.18 blocks of radius per vertical block between the beacon and cloud sample.
- Caps the radius at 192 blocks.
- Uses a soft 10–18 block feather at the edge to blend naturally into surrounding cloud density.
- Supports up to 32 nearby active beacons in the shader uniform data.

The opening is made by reducing cloud density at the sample position, so the surrounding BSL cloud noise, lighting, and scattering remain in use.

## Important

This branch adds a runtime BSL source patch through Iris and registers dynamic uniforms with Iris shader programs. The code compiling successfully does not yet prove the effect works in-game. The first runtime test must use BSL 10.1.8 with volumetric clouds enabled. Other shader packs are not supported by this first target yet.

## Build

Run `gradle build` with Java 25. GitHub Actions builds the mod JAR for this branch.
