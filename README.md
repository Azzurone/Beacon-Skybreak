# Beacon Skybreak

A client-side Fabric mod for Minecraft 26.3 that replaces the vanilla cloud surface near active beacons with a procedural, animated cloud field containing real geometry openings around beacon beams.

## Current implementation
- Detects loaded, active beacons with complete beacon pyramids.
- Generates a world-anchored, drifting cloud field from procedural noise (no static cloud PNG).
- Builds volumetric, shaded cloud cells instead of a flat cloud sheet.
- Removes cloud cells around each active beam to create a geometry cutout.
- Opening radius starts at 80 blocks, expands with vertical distance, and is capped at 192 blocks.
- Does not require Better Clouds. YACL is not required by the current build.

## Build
Targets Minecraft 26.3, Fabric Loader, Fabric API, and Java 25. GitHub Actions builds the mod with Gradle.

## Compatibility status
Shader-pack compatibility is not yet verified. The current renderer is a standalone foundation and is not a full port of Better Clouds' renderer or shader pipeline.