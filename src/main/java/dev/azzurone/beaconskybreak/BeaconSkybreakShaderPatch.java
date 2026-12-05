package dev.azzurone.beaconskybreak;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runtime source patch for the BSL 10 cloud library.
 *
 * Iris supplies fully-expanded shader source to its ProgramSet. This patch
 * changes only BSL programs that contain the known cloud-rendering functions;
 * other shader packs and unrelated programs are returned untouched.
 */
public final class BeaconSkybreakShaderPatch {
    private static final Logger LOGGER = LoggerFactory.getLogger("Beacon Skybreak");
    private static volatile boolean loggedApplied;
    private static volatile boolean loggedMismatch;

    private static final String UNIFORMS_AND_MASK = """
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

    private static final String CLOUD_LIBRARY_ANCHOR = "float CloudSampleBasePerlin(";
    private static final String SKYBOX_SAMPLE =
            "float noise = CloudSample(cloudCoord, wind, currentStep, sunCoverage, dither);";
    private static final String VOLUMETRIC_SAMPLE =
            "noise *= step(lowerY, samplePos.y) * step(samplePos.y, upperY);";

    private BeaconSkybreakShaderPatch() {}

    public static String patch(String source) {
        if (source == null || !source.contains("vec4 DrawCloudVolumetric(")) {
            return source;
        }
        if (source.contains("SkybreakBeaconCloudDensity(")) {
            return source;
        }
        if (!source.contains(CLOUD_LIBRARY_ANCHOR)
                || !source.contains("vec4 DrawCloudSkybox(")
                || !source.contains(SKYBOX_SAMPLE)
                || !source.contains(VOLUMETRIC_SAMPLE)) {
            if (!loggedMismatch) {
                loggedMismatch = true;
                LOGGER.warn("Found a volumetric cloud shader, but its source did not match the BSL 10.1.8 patch anchors. No cloud source was changed.");
            }
            return source;
        }

        int insertion = source.indexOf(CLOUD_LIBRARY_ANCHOR);
        String patched = source.substring(0, insertion) + UNIFORMS_AND_MASK + "\n\n"
                + source.substring(insertion);

        patched = patched.replaceFirst(
                java.util.regex.Pattern.quote(SKYBOX_SAMPLE),
                java.util.regex.Matcher.quoteReplacement(
                        SKYBOX_SAMPLE + "\n\t\t\tnoise *= SkybreakBeaconCloudDensity(cameraPosition + planeCoord, cameraPosition);"));

        patched = patched.replaceFirst(
                java.util.regex.Pattern.quote(VOLUMETRIC_SAMPLE),
                java.util.regex.Matcher.quoteReplacement(
                        VOLUMETRIC_SAMPLE + "\n\t\tnoise *= SkybreakBeaconCloudDensity(samplePos, cameraPos);"));

        if (!loggedApplied) {
            loggedApplied = true;
            LOGGER.info("Applied the BSL cloud cutout patch to Iris shader source.");
        }
        return patched;
    }
}
