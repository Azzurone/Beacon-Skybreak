package dev.azzurone.beaconskybreak;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runtime source patches for the BSL 10.1.8 shader pack.
 *
 * BSL's DrawCloudVolumetric/DrawCloudSkybox functions are also used for
 * reflected clouds. The visible vanilla-cloud pass is a separate program,
 * gbuffers_clouds, so it must be patched independently.
 */
public final class BeaconSkybreakShaderPatch {
    private static final Logger LOGGER = LoggerFactory.getLogger("Beacon Skybreak");
    private static volatile boolean loggedReflections;
    private static volatile boolean loggedVisibleClouds;
    private static volatile boolean loggedMismatch;

    private static final String REFLECTION_PATCH = """
            uniform vec4 skybreakBeaconData[32];
            uniform int skybreakBeaconCount;

            float SkybreakBeaconCloudDensity(vec3 sampleWorldPos, vec3 cameraWorldPos) {
                float densityMask = 1.0;
                vec2 sampleRelative = sampleWorldPos.xz - cameraWorldPos.xz;

                for (int i = 0; i < 32; i++) {
                    if (i >= skybreakBeaconCount) break;

                    vec4 beacon = skybreakBeaconData[i];
                    vec2 delta = sampleRelative - beacon.xz;
                    float verticalDistance = max(sampleWorldPos.y - (cameraWorldPos.y + beacon.y), 0.0);
                    float radius = min(192.0, 80.0 + verticalDistance * 0.18);
                    float feather = clamp(radius * 0.075, 10.0, 18.0);
                    float outsideOpening = smoothstep(radius - feather, radius + feather, length(delta));

                    densityMask = min(densityMask, outsideOpening);
                }

                return densityMask;
            }
            """;

    private static final String VISIBLE_CLOUD_PATCH = """
            uniform vec4 skybreakBeaconData[32];
            uniform int skybreakBeaconCount;

            float SkybreakBeaconVisibleCloudMask(vec3 sampleRelativePos) {
                float densityMask = 1.0;

                for (int i = 0; i < 32; i++) {
                    if (i >= skybreakBeaconCount) break;

                    vec4 beacon = skybreakBeaconData[i];
                    vec2 delta = sampleRelativePos.xz - beacon.xz;
                    float verticalDistance = max(sampleRelativePos.y - beacon.y, 0.0);
                    float radius = min(192.0, 80.0 + verticalDistance * 0.18);
                    float feather = clamp(radius * 0.075, 10.0, 18.0);
                    densityMask = min(densityMask,
                        smoothstep(radius - feather, radius + feather, length(delta)));
                }

                return densityMask;
            }
            """;

    private static final String CLOUD_LIBRARY_ANCHOR = "float CloudSampleBasePerlin(";
    private static final String SKYBOX_SAMPLE =
            "float noise = CloudSample(cloudCoord, wind, currentStep, sunCoverage, dither);";
    private static final String VOLUMETRIC_SAMPLE =
            "noise *= step(lowerY, samplePos.y) * step(samplePos.y, upperY);";

    private BeaconSkybreakShaderPatch() {}

    public static String patch(String source) {
        if (source == null) return null;

        String patched = patchVisibleCloudProgram(source);
        patched = patchReflectedCloudFunctions(patched);
        return patched;
    }

    private static String patchVisibleCloudProgram(String source) {
        if (!source.contains("#if CLOUDS != 3")
                || !source.contains("vec3 worldPos = ToWorld(viewPos);")
                || !source.contains("gl_FragData[0] = albedo;")
                || !source.contains("#ifdef FSH")
                || source.contains("SkybreakBeaconVisibleCloudMask(")) {
            return source;
        }

        String fshMarker = "#ifdef FSH";
        String patched = source.replaceFirst(
                java.util.regex.Pattern.quote(fshMarker),
                java.util.regex.Matcher.quoteReplacement(fshMarker + "\n" + VISIBLE_CLOUD_PATCH));

        String worldPositionLine = "vec3 worldPos = ToWorld(viewPos);";
        patched = patched.replaceFirst(
                java.util.regex.Pattern.quote(worldPositionLine),
                java.util.regex.Matcher.quoteReplacement(
                        worldPositionLine + "\n\talbedo.a *= SkybreakBeaconVisibleCloudMask(worldPos);"));

        if (!loggedVisibleClouds) {
            loggedVisibleClouds = true;
            LOGGER.info("Applied the BSL visible-cloud cutout patch to gbuffers_clouds.");
        }
        return patched;
    }

    private static String patchReflectedCloudFunctions(String source) {
        if (!source.contains("vec4 DrawCloudVolumetric(")
                || source.contains("SkybreakBeaconCloudDensity(")) {
            return source;
        }
        if (!source.contains(CLOUD_LIBRARY_ANCHOR)
                || !source.contains("vec4 DrawCloudSkybox(")
                || !source.contains(SKYBOX_SAMPLE)
                || !source.contains(VOLUMETRIC_SAMPLE)) {
            if (!loggedMismatch) {
                loggedMismatch = true;
                LOGGER.warn("Found BSL cloud functions, but their source did not match the expected 10.1.8 anchors.");
            }
            return source;
        }

        int insertion = source.indexOf(CLOUD_LIBRARY_ANCHOR);
        String patched = source.substring(0, insertion) + REFLECTION_PATCH + "\n\n"
                + source.substring(insertion);

        patched = patched.replaceFirst(
                java.util.regex.Pattern.quote(SKYBOX_SAMPLE),
                java.util.regex.Matcher.quoteReplacement(
                        SKYBOX_SAMPLE + "\n\t\t\tnoise *= SkybreakBeaconCloudDensity(cameraPosition + planeCoord, cameraPosition);"));

        patched = patched.replaceFirst(
                java.util.regex.Pattern.quote(VOLUMETRIC_SAMPLE),
                java.util.regex.Matcher.quoteReplacement(
                        VOLUMETRIC_SAMPLE + "\n\t\tnoise *= SkybreakBeaconCloudDensity(samplePos, cameraPos);"));

        if (!loggedReflections) {
            loggedReflections = true;
            LOGGER.info("Applied the BSL reflected-cloud cutout patch.");
        }
        return patched;
    }
}
