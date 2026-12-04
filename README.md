# Beacon Skybreak

Beacon Skybreak is a client-side Fabric mod for Minecraft 26.3 that packages the Better Clouds rendering engine and adds beacon-driven openings to its custom cloud formations.

## Bundled cloud engine

- Includes Better Clouds 1.15.1 for Minecraft 26.3 Fabric inside the Beacon Skybreak distribution.
- Includes its required YetAnotherConfigLib (YACL) runtime, so players do not need to download either separately.
- Retains Better Clouds' cloud generator, rendering pipeline, shader programs, textures, and cloud-style presets.
- Preserves upstream Better Clouds attribution and its MPL-2.0 license notice in the bundled component.

## Beacon Skybreak integration

- Detects loaded, active beacons with complete beacon pyramids.
- Filters cloud sample points around each active beacon column in the Better Clouds generator, producing gaps in the generated cloud formations rather than drawing a fake overlay.
- Opening radius starts at 80 blocks, expands with cloud height above the beacon, and is capped at 192 blocks.
- Filters a temporary view of cached cloud samples; the original cache is not modified, so openings can update as beacons appear, disappear, or move out of range.
- Better Clouds' own rendering pipeline remains responsible for cloud appearance, lighting, animation, and fog.

## Shader packs

The integration modifies Better Clouds' generated cloud geometry before it is uploaded. It does not replace Better Clouds' rendering pipeline. Shader-pack compatibility still requires in-game testing with each shader.

## Credits and licenses

Better Clouds is created by Qendolin and contributors and is licensed under the Mozilla Public License 2.0. Its original license is included in the bundled Better Clouds JAR. YetAnotherConfigLib is licensed under LGPL-3.0-or-later. Their respective notices and licenses remain with the bundled components.

## Build

Targets Minecraft 26.3, Fabric Loader 0.19.5+, Fabric API, and Java 25.