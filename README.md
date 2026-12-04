# Beacon Skybreak

A client-side Fabric mod for Minecraft 26.3 that cuts dynamic openings into the vanilla cloud geometry around active beacon beams.

## Current implementation
- Detects loaded, active beacons with complete beacon pyramids.
- Removes vanilla cloud mesh cells inside a circular opening around each active beam.
- Opening radius starts at 80 blocks, expands with cloud height above the beacon, and is capped at 192 blocks.
- Uses Minecraft's own cloud texture, cloud animation, cloud tint, lighting, fog, and render pipeline.
- Does not require Better Clouds or YACL.
- Does not change blocks, beacon behaviour, or server state.

## Shader-pack approach
The mod edits the vanilla cloud mesh before it is uploaded, rather than drawing a separate cloud renderer. This preserves the normal vanilla cloud render path and gives shader packs a much better chance of continuing to render the clouds. Compatibility with individual shader packs still needs in-game verification.

## Build
Targets Minecraft 26.3, Fabric Loader, Fabric API, and Java 25. GitHub Actions builds the mod with Gradle.
