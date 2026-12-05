package dev.azzurone.beaconskybreak;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runtime source patches for BSL 10.1.8.
 *
 * Iris passes sourceProvider output through its GLSL preprocessor before this
 * mod receives it. Consequently, conditional markers such as #ifdef FSH and
 * #if CLOUDS != 3 are already gone here. Patch the expanded/preprocessed text.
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
                    densityMask = min(densityMask,
                        smoothstep(radius - feather, radius + feather, length(delta)));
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
        return patchReflectedCloudFunctions(patched);
    }

    private static String patchVisibleCloudProgram(String source) {
        if (!source.contains("vec3 worldPos = ToWorld(viewPos);")
                || !source.contains("gl_FragData[0] = albedo;")
                || source.contains("SkybreakBeaconVisibleCloudMask(")) {
            return source;
        }

        int versionEnd = source.startsWith("#version")
                ? source.indexOf('\n') + 1 : 0;
        if (versionEnd < 0) versionEnd = 0;
        String withUniforms = source.substring(0, versionEnd) + """
                uniform vec4 skybreakBeaconData[32];
                uniform int skybreakBeaconCount;

                """ + source.substring(versionEnd);

        int mainStart = withUniforms.indexOf("void main()");
        if (mainStart < 0) {
            logMismatch("visible-cloud program had no main() function");
            return source;
        }
        String withHelper = withUniforms.substring(0, mainStart)
                + VISIBLE_CLOUD_PATCH + "\n"
                + withUniforms.substring(mainStart);

        String worldPositionLine = "vec3 worldPos = ToWorld(viewPos);";
        String patched = withHelper.replace(worldPositionLine,
                worldPositionLine + "\n\talbedo.a *= SkybreakBeaconVisibleCloudMask(worldPos);");

        if (!loggedVisibleClouds) {
            loggedVisibleClouds = true;
            LOGGER.info("Beacon Skybreak patched the expanded BSL visible-cloud fragment source.");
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
            logMismatch("expanded BSL cloud-library source did not match expected sampling anchors");
            return source;
        }

        int insertion = source.indexOf(CLOUD_LIBRARY_ANCHOR);
        String patched = source.substring(0, insertion) + REFLECTION_PATCH + "\n\n"
                + source.substring(insertion);
        patched = patched.replace(SKYBOX_SAMPLE,
                SKYBOX_SAMPLE + "\n\t\t\tnoise *= SkybreakBeaconCloudDensity(cameraPosition + planeCoord, cameraPosition);");
        patched = patched.replace(VOLUMETRIC_SAMPLE,
                VOLUMETRIC_SAMPLE + "\n\t\tnoise *= SkybreakBeaconCloudDensity(samplePos, cameraPos);");

        if (!loggedReflections) {
            loggedReflections = true;
            LOGGER.info("Beacon Skybreak patched the expanded BSL cloud-density sampling functions.");
        }
        return patched;
    }

    private static void logMismatch(String reason) {
        if (!loggedMismatch) {
            loggedMismatch = true;
            LOGGER.warn("Beacon Skybreak could not patch BSL source: " + reason);
        }
    }
}
